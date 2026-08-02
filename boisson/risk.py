"""Position sizing, stop/target placement and the portfolio guardrails.

The model proposes; this module disposes. Nothing reaches the broker without
passing every gate here, and every rejection carries a reason that gets logged.
"""

from __future__ import annotations

import logging
from dataclasses import dataclass
from datetime import timedelta

from .config import Config
from .models import (
    Account,
    AssetClass,
    BrokerPosition,
    ManagedPosition,
    Side,
    TradeIdea,
    utcnow,
)
from .storage import Storage

log = logging.getLogger(__name__)


@dataclass(slots=True)
class Sizing:
    ok: bool
    reason: str
    qty: float = 0.0
    entry_price: float = 0.0
    stop_loss: float = 0.0
    take_profit: float = 0.0
    notional: float = 0.0
    risk_amount: float = 0.0

    @property
    def reward_risk(self) -> float:
        risk = abs(self.entry_price - self.stop_loss)
        return abs(self.take_profit - self.entry_price) / risk if risk else 0.0


def _reject(reason: str) -> Sizing:
    return Sizing(ok=False, reason=reason)


class RiskManager:
    def __init__(self, config: Config, storage: Storage) -> None:
        self.config = config
        self.risk = config.risk
        self.storage = storage

    # ----------------------------------------------------------- portfolio

    def book_equity(self, account: Account, positions: list[BrokerPosition]) -> float:
        """Equity of the dedicated book, not of the whole brokerage account.

        The agent is funded with `allocation`; profits compound into the book and
        losses shrink it, but it never sizes against money it was not given, and
        never against more than the account actually holds.
        """
        realised = self.storage.realised_pnl_total()
        unrealised = sum(p.unrealised_pnl for p in positions)
        book = self.config.allocation + realised + unrealised
        return max(0.0, min(book, account.equity))

    def gross_exposure(self, positions: list[BrokerPosition]) -> float:
        return sum(p.notional for p in positions)

    # ----------------------------------------------------------- kill zone

    def daily_loss_breached(self, account: Account) -> tuple[bool, float]:
        """True once the day's drawdown exceeds the configured limit."""
        day_open = self.storage.day_open_equity(account.equity)
        if day_open <= 0:
            return False, 0.0
        drawdown = (day_open - account.equity) / day_open
        return drawdown >= self.risk.max_daily_loss_pct, drawdown

    # -------------------------------------------------------------- levels

    def _stop_pct(self, idea: TradeIdea) -> float:
        pct = idea.stop_loss_pct if idea.stop_loss_pct else self.risk.default_stop_pct
        return max(self.risk.min_stop_pct, min(pct, self.risk.max_stop_pct))

    def _take_profit_pct(self, idea: TradeIdea, stop_pct: float) -> float:
        pct = idea.take_profit_pct if idea.take_profit_pct else self.risk.default_take_profit_pct
        # Never accept a target that pays less than 1.2x what it risks.
        return max(pct, stop_pct * 1.2)

    def levels(self, entry: float, side: Side, stop_pct: float, tp_pct: float) -> tuple[float, float]:
        if side is Side.LONG:
            return entry * (1 - stop_pct), entry * (1 + tp_pct)
        return entry * (1 + stop_pct), entry * (1 - tp_pct)

    def _confidence_scale(self, confidence: float) -> float:
        """Half size at the confidence floor, full size at certainty."""
        floor = self.risk.min_confidence
        if confidence >= 1.0 or floor >= 1.0:
            return 1.0
        span = max(1e-6, 1.0 - floor)
        return 0.5 + 0.5 * min(1.0, max(0.0, (confidence - floor) / span))

    # ------------------------------------------------------------ the gate

    def evaluate_entry(
        self,
        idea: TradeIdea,
        price: float,
        account: Account,
        positions: list[BrokerPosition],
        managed: dict[str, ManagedPosition],
        symbol: str,
    ) -> Sizing:
        cfg, risk = self.config, self.risk

        if idea.action not in ("buy", "short"):
            return _reject(f"non-entry action {idea.action}")
        if idea.action == "short" and not risk.allow_short:
            return _reject("shorting disabled")
        if idea.confidence < risk.min_confidence:
            return _reject(f"confidence {idea.confidence:.2f} < {risk.min_confidence:.2f}")

        if idea.asset_class is AssetClass.CRYPTO and not cfg.universe.trade_crypto:
            return _reject("crypto disabled")
        if idea.asset_class is AssetClass.EQUITY and not cfg.universe.trade_equities:
            return _reject("equities disabled")

        upper = symbol.upper()
        deny = {s.upper() for s in cfg.universe.denylist}
        allow = {s.upper() for s in cfg.universe.allowlist}
        if upper in deny:
            return _reject("symbol on denylist")
        if allow and upper not in allow:
            return _reject("symbol not on allowlist")

        if price <= 0:
            return _reject("no price")
        if idea.asset_class is AssetClass.EQUITY and price < cfg.universe.min_equity_price:
            return _reject(f"price {price:.2f} below floor {cfg.universe.min_equity_price:.2f}")

        if symbol in managed or any(p.symbol == symbol for p in positions):
            return _reject("already holding this symbol")
        if len(positions) >= risk.max_open_positions:
            return _reject(f"at position cap ({risk.max_open_positions})")

        if risk.symbol_cooldown_minutes:
            last = self.storage.last_entry_time(symbol)
            if last and utcnow() - last < timedelta(minutes=risk.symbol_cooldown_minutes):
                return _reject(f"cooldown active on {symbol}")

        breached, drawdown = self.daily_loss_breached(account)
        if breached:
            return _reject(f"daily loss limit hit ({drawdown:.1%})")

        side = Side.LONG if idea.action == "buy" else Side.SHORT
        stop_pct = self._stop_pct(idea)
        tp_pct = self._take_profit_pct(idea, stop_pct)
        stop_loss, take_profit = self.levels(price, side, stop_pct, tp_pct)

        equity = self.book_equity(account, positions)
        if equity <= 0:
            return _reject("book equity exhausted")

        risk_amount = equity * risk.risk_per_trade_pct * self._confidence_scale(idea.confidence)
        stop_distance = abs(price - stop_loss)
        if stop_distance <= 0:
            return _reject("degenerate stop distance")

        qty = risk_amount / stop_distance

        # Cap 1: single-position notional.
        max_notional = equity * risk.max_position_pct
        qty = min(qty, max_notional / price)

        # Cap 2: total gross exposure across the book.
        room = equity * risk.max_gross_exposure_pct - self.gross_exposure(positions)
        if room <= 0:
            return _reject("gross exposure cap reached")
        qty = min(qty, room / price)

        # Cap 3: cash actually available.
        spendable = min(account.buying_power, account.cash if account.cash > 0 else account.buying_power)
        if spendable <= 0:
            return _reject("no buying power")
        qty = min(qty, (spendable * 0.98) / price)

        if qty <= 0:
            return _reject("sizing collapsed to zero")

        notional = qty * price
        if notional < risk.min_order_notional:
            return _reject(
                f"notional {notional:.2f} below minimum {risk.min_order_notional:.2f}"
            )

        return Sizing(
            ok=True,
            reason="ok",
            qty=qty,
            entry_price=price,
            stop_loss=stop_loss,
            take_profit=take_profit,
            notional=notional,
            risk_amount=min(risk_amount, notional * stop_pct),
        )

    # ------------------------------------------------------- exit handling

    def exit_reason(self, pos: ManagedPosition, price: float) -> str | None:
        """Why this position should be closed right now, or None to hold."""
        if pos.stop_hit(price):
            return "stop_loss"
        if pos.target_hit(price):
            return "take_profit"
        if self.risk.max_holding_hours:
            age_hours = (utcnow() - pos.opened_at).total_seconds() / 3600
            if age_hours >= self.risk.max_holding_hours:
                return "max_holding_time"
        return None

    def update_trailing(self, pos: ManagedPosition, price: float) -> bool:
        """Ratchet the stop upward (long) or downward (short). True if it moved."""
        moved = False
        if pos.peak_price == 0:
            pos.peak_price = pos.entry_price

        better = price > pos.peak_price if pos.side is Side.LONG else price < pos.peak_price
        if better:
            pos.peak_price = price
            moved = True

        gain = (
            (pos.peak_price - pos.entry_price) / pos.entry_price
            if pos.side is Side.LONG
            else (pos.entry_price - pos.peak_price) / pos.entry_price
        )

        if (
            self.risk.breakeven_trigger_pct
            and not pos.breakeven_armed
            and gain >= self.risk.breakeven_trigger_pct
        ):
            pos.stop_loss = pos.entry_price
            pos.breakeven_armed = True
            moved = True
            log.info("%s stop moved to break-even at %.4f", pos.symbol, pos.entry_price)

        if self.risk.trailing_stop_pct and pos.breakeven_armed:
            trail = (
                pos.peak_price * (1 - self.risk.trailing_stop_pct)
                if pos.side is Side.LONG
                else pos.peak_price * (1 + self.risk.trailing_stop_pct)
            )
            tighter = trail > pos.stop_loss if pos.side is Side.LONG else trail < pos.stop_loss
            if tighter:
                pos.stop_loss = trail
                moved = True

        return moved
