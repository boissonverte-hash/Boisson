"""The cycle: reconcile → protect → read the news → decide → size → execute.

Ordering matters. Existing positions are protected before any new risk is taken,
so a cycle that fails halfway through analysis still honours every stop.
"""

from __future__ import annotations

import logging
import signal
import time
from dataclasses import dataclass, field
from datetime import datetime

from .brain import Brain
from .broker import build_broker
from .broker.base import Broker
from .config import Config
from .models import (
    Account,
    AssetClass,
    BrokerPosition,
    ManagedPosition,
    NewsItem,
    Side,
    TradeIdea,
    utcnow,
)
from .news import NewsAggregator, RSSSource
from .risk import RiskManager, Sizing
from .storage import Storage

log = logging.getLogger(__name__)


@dataclass
class CycleReport:
    started_at: datetime = field(default_factory=utcnow)
    equity: float = 0.0
    book_equity: float = 0.0
    open_positions: int = 0
    news_seen: int = 0
    ideas: int = 0
    entries: list[str] = field(default_factory=list)
    exits: list[str] = field(default_factory=list)
    rejections: list[str] = field(default_factory=list)
    notes: list[str] = field(default_factory=list)
    market_read: str = ""
    halted: bool = False

    @property
    def duration_seconds(self) -> float:
        return (utcnow() - self.started_at).total_seconds()


def build_news_aggregator(config: Config, storage: Storage) -> NewsAggregator:
    sources = []
    if config.news.rss_feeds:
        sources.append(
            RSSSource(config.news.rss_feeds, timeout=config.news.request_timeout_seconds)
        )
    if config.news.use_alpaca_news and config.alpaca_api_key and config.alpaca_secret_key:
        from .news.alpaca_news import AlpacaNewsSource

        sources.append(
            AlpacaNewsSource(
                config.alpaca_api_key,
                config.alpaca_secret_key,
                config.news.alpaca_news_symbols,
            )
        )
    return NewsAggregator(sources, config.news, storage)


class Engine:
    def __init__(
        self,
        config: Config,
        broker: Broker | None = None,
        brain: Brain | None = None,
        storage: Storage | None = None,
        aggregator: NewsAggregator | None = None,
    ) -> None:
        self.config = config
        self.storage = storage or Storage(config.db_path)
        self.broker = broker or build_broker(config)
        self.brain = brain if brain is not None else Brain(config)
        self.news = aggregator or build_news_aggregator(config, self.storage)
        self.risk = RiskManager(config, self.storage)
        self._cycle_count = 0
        self._stop_requested = False

    # ------------------------------------------------------------ lifecycle

    def request_stop(self, *_: object) -> None:
        log.info("stop requested — finishing current cycle")
        self._stop_requested = True

    def install_signal_handlers(self) -> None:
        for sig in (signal.SIGINT, signal.SIGTERM):
            try:
                signal.signal(sig, self.request_stop)
            except (ValueError, OSError):  # not in the main thread
                pass

    def run_forever(self) -> None:
        self.install_signal_handlers()
        log.info(
            "boisson starting: mode=%s allocation=%.2f %s cycle=%ss model=%s",
            self.config.mode,
            self.config.allocation,
            self.config.base_currency,
            self.config.cycle_seconds,
            self.config.llm.model,
        )
        while not self._stop_requested:
            started = time.monotonic()
            try:
                report = self.run_cycle()
                log_cycle(report)
            except Exception:
                log.exception("cycle failed — continuing")
            if self._stop_requested:
                break
            elapsed = time.monotonic() - started
            delay = max(5.0, self.config.cycle_seconds - elapsed)
            _interruptible_sleep(delay, lambda: self._stop_requested)
        log.info("boisson stopped")

    # ---------------------------------------------------------------- halt

    def is_halted(self) -> tuple[bool, str]:
        if self.config.halt_file.exists():
            return True, "HALT file present"
        halted_day = self.storage.get_kv("halted_day")
        if halted_day == utcnow().strftime("%Y-%m-%d"):
            return True, "daily loss limit reached earlier today"
        return False, ""

    # --------------------------------------------------------------- cycle

    def run_cycle(self) -> CycleReport:
        report = CycleReport()
        self._cycle_count += 1

        account = self.broker.get_account()
        positions = self.broker.get_positions()
        self.storage.record_equity(account.equity)
        report.equity = account.equity

        managed = self.storage.get_positions()
        self._reconcile(positions, managed, report)
        managed = self.storage.get_positions()

        # Protect first: stops and targets run before anything else can consume time.
        positions = self._manage_open_positions(positions, managed, report)
        managed = self.storage.get_positions()

        report.book_equity = self.risk.book_equity(account, positions)
        report.open_positions = len(positions)

        halted, why = self.is_halted()
        breached, drawdown = self.risk.daily_loss_breached(account)
        if breached and not halted:
            halted, why = True, f"daily loss {drawdown:.2%} >= {self.config.risk.max_daily_loss_pct:.2%}"
            self.storage.set_kv("halted_day", utcnow().strftime("%Y-%m-%d"))
            log.warning("HALT: %s", why)
            if self.config.flatten_on_daily_loss:
                for pos in list(positions):
                    self._close(pos.symbol, pos.asset_class, "daily_loss_flatten", report)
                positions = self.broker.get_positions()

        if halted:
            report.halted = True
            report.notes.append(f"halted: {why}")
            return report

        items = self.news.collect()
        report.news_seen = len(items)

        review_due = bool(positions) and self._cycle_count % self.config.position_review_cycles == 0
        if not items and not review_due:
            report.notes.append("no new headlines — skipping analysis")
            return report

        analysis = self.brain.analyse(
            items, account, positions, managed, report.book_equity
        )
        report.market_read = analysis.market_read
        report.ideas = len(analysis.ideas)

        for idea in analysis.ideas:
            try:
                self._act_on(idea, account, positions, managed, items, report)
            except Exception:
                log.exception("failed to act on %s", idea.symbol)
            positions = self.broker.get_positions()
            managed = self.storage.get_positions()

        return report

    # ----------------------------------------------------------- reconcile

    def _reconcile(
        self,
        positions: list[BrokerPosition],
        managed: dict[str, ManagedPosition],
        report: CycleReport,
    ) -> None:
        """Make our book agree with the broker's."""
        broker_symbols = {p.symbol for p in positions}

        # Gone at the broker: a native bracket fired, or a human closed it.
        for symbol, pos in managed.items():
            if symbol in broker_symbols:
                continue
            price = self.broker.get_price(symbol, pos.asset_class) or pos.entry_price
            pnl = (price - pos.entry_price) * pos.qty
            if pos.side is Side.SHORT:
                pnl = -pnl
            self.storage.log_trade(
                symbol, pos.side.value, "close", pos.qty, price, pnl, "closed outside the engine"
            )
            self.storage.delete_position(symbol)
            report.exits.append(f"{symbol} reconciled closed (~{pnl:+.2f})")
            log.info("reconciled %s as closed at the broker (pnl ~%.2f)", symbol, pnl)

        # Present at the broker but untracked: adopt it so it gets a stop.
        for pos in positions:
            if pos.symbol in managed:
                continue
            stop_pct = self.config.risk.default_stop_pct
            tp_pct = self.config.risk.default_take_profit_pct
            stop, target = self.risk.levels(pos.entry_price, pos.side, stop_pct, tp_pct)
            adopted = ManagedPosition(
                symbol=pos.symbol,
                asset_class=pos.asset_class,
                side=pos.side,
                qty=pos.qty,
                entry_price=pos.entry_price,
                stop_loss=stop,
                take_profit=target,
                opened_at=utcnow(),
                thesis="adopted: pre-existing position",
                broker_managed=False,
                peak_price=pos.entry_price,
            )
            self.storage.upsert_position(adopted)
            report.notes.append(f"adopted untracked position {pos.symbol}")
            log.info("adopted untracked position %s with default levels", pos.symbol)

    # ------------------------------------------------------ exit machinery

    def _manage_open_positions(
        self,
        positions: list[BrokerPosition],
        managed: dict[str, ManagedPosition],
        report: CycleReport,
    ) -> list[BrokerPosition]:
        if not managed:
            return positions

        closed_any = False
        for symbol, pos in managed.items():
            price = self.broker.get_price(symbol, pos.asset_class)
            if not price:
                report.notes.append(f"{symbol}: no price, holding")
                continue

            if self.risk.update_trailing(pos, price):
                self.storage.upsert_position(pos)

            reason = self.risk.exit_reason(pos, price)
            if not reason:
                continue

            # A broker-side bracket already handles stop/target for equities.
            if pos.broker_managed and reason in ("stop_loss", "take_profit"):
                continue

            self._close(symbol, pos.asset_class, reason, report)
            closed_any = True

        return self.broker.get_positions() if closed_any else positions

    def _close(
        self, symbol: str, asset_class: AssetClass, reason: str, report: CycleReport
    ) -> bool:
        managed = self.storage.get_positions().get(symbol)
        result = self.broker.close_position(symbol, asset_class)
        if not result.ok:
            log.error("close %s failed: %s", symbol, result.detail)
            report.notes.append(f"{symbol}: close failed ({result.detail})")
            return False

        exit_price = result.price or self.broker.get_price(symbol, asset_class) or 0.0
        pnl = None
        if managed and exit_price:
            pnl = (exit_price - managed.entry_price) * managed.qty
            if managed.side is Side.SHORT:
                pnl = -pnl

        self.storage.log_trade(
            symbol,
            managed.side.value if managed else "long",
            "close",
            managed.qty if managed else result.qty,
            exit_price,
            pnl,
            reason,
        )
        self.storage.delete_position(symbol)
        self.storage.log_decision(symbol, "close", 1.0, True, reason)
        label = f"{symbol} closed ({reason}"
        label += f", pnl {pnl:+.2f})" if pnl is not None else ")"
        report.exits.append(label)
        log.info("closed %s: %s pnl=%s", symbol, reason, f"{pnl:+.2f}" if pnl is not None else "n/a")
        return True

    # ----------------------------------------------------- entry machinery

    def _act_on(
        self,
        idea: TradeIdea,
        account: Account,
        positions: list[BrokerPosition],
        managed: dict[str, ManagedPosition],
        items: list[NewsItem],
        report: CycleReport,
    ) -> None:
        if idea.action == "close":
            held = next(
                (p for p in positions if p.symbol.upper().startswith(idea.symbol.upper())), None
            )
            if not held:
                self.storage.log_decision(
                    idea.symbol, "close", idea.confidence, False, "not held", idea.thesis
                )
                return
            self._close(held.symbol, held.asset_class, "model_exit", report)
            return

        symbol = self.broker.resolve_symbol(idea.symbol, idea.asset_class)
        if not symbol:
            self._reject(idea, "symbol not tradable at broker", report)
            return

        if not self.broker.is_market_open(idea.asset_class):
            if not (
                idea.asset_class is AssetClass.EQUITY
                and self.config.universe.equities_extended_hours
            ):
                self._reject(idea, "market closed", report)
                return

        price = self.broker.get_price(symbol, idea.asset_class)
        if not price:
            self._reject(idea, "no price available", report)
            return

        sizing = self.risk.evaluate_entry(
            idea, price, account, positions, managed, symbol
        )
        if not sizing.ok:
            self._reject(idea, sizing.reason, report)
            return

        qty = self.broker.round_qty(symbol, idea.asset_class, sizing.qty)
        if qty <= 0 or qty * price < self.config.risk.min_order_notional:
            self._reject(idea, f"quantity rounds to {qty:g}, below tradable size", report)
            return

        side = Side.LONG if idea.action == "buy" else Side.SHORT
        broker_managed = self.broker.supports_broker_bracket(idea.asset_class, qty)

        result = self.broker.open_position(
            symbol=symbol,
            asset_class=idea.asset_class,
            side=side,
            qty=qty,
            stop_loss=sizing.stop_loss,
            take_profit=sizing.take_profit,
            extended_hours=self.config.universe.equities_extended_hours,
        )
        if not result.ok:
            self._reject(idea, result.detail, report)
            return

        entry = result.price or price
        # Levels were computed off the pre-trade price; re-anchor them to the fill.
        stop_pct = abs(sizing.entry_price - sizing.stop_loss) / sizing.entry_price
        tp_pct = abs(sizing.take_profit - sizing.entry_price) / sizing.entry_price
        stop, target = self.risk.levels(entry, side, stop_pct, tp_pct)

        position = ManagedPosition(
            symbol=symbol,
            asset_class=idea.asset_class,
            side=side,
            qty=qty,
            entry_price=entry,
            stop_loss=stop,
            take_profit=target,
            opened_at=utcnow(),
            thesis=idea.thesis,
            broker_managed=broker_managed,
            peak_price=entry,
            order_id=result.order_id,
        )
        self.storage.upsert_position(position)
        self.storage.log_trade(symbol, side.value, "open", qty, entry, None, idea.thesis[:200])
        self.storage.log_decision(
            symbol,
            idea.action,
            idea.confidence,
            True,
            "executed",
            idea.thesis,
            {
                "qty": qty,
                "entry": entry,
                "stop": stop,
                "target": target,
                "notional": qty * entry,
                "risk_amount": sizing.risk_amount,
                "reward_risk": round(sizing.reward_risk, 2),
                "broker_managed": broker_managed,
                "headlines": [
                    items[i].headline for i in idea.news_indexes if 0 <= i < len(items)
                ][:5],
            },
        )
        line = (
            f"{symbol} {side.value} {qty:g} @ {entry:.4f} "
            f"(stop {stop:.4f} / target {target:.4f}, "
            f"{qty * entry:.2f} {self.config.base_currency}, conf {idea.confidence:.2f})"
        )
        report.entries.append(line)
        log.info("ENTRY %s — %s", line, idea.thesis[:160])

    def _reject(self, idea: TradeIdea, reason: str, report: CycleReport) -> None:
        self.storage.log_decision(
            idea.symbol, idea.action, idea.confidence, False, reason, idea.thesis
        )
        report.rejections.append(f"{idea.symbol} {idea.action}: {reason}")
        log.info("rejected %s %s — %s", idea.action, idea.symbol, reason)


def _interruptible_sleep(seconds: float, should_stop) -> None:
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        if should_stop():
            return
        time.sleep(min(1.0, deadline - time.monotonic()))


def log_cycle(report: CycleReport) -> None:
    log.info(
        "cycle done in %.1fs | equity %.2f | book %.2f | positions %d | news %d | ideas %d"
        " | entries %d | exits %d%s",
        report.duration_seconds,
        report.equity,
        report.book_equity,
        report.open_positions,
        report.news_seen,
        report.ideas,
        len(report.entries),
        len(report.exits),
        " | HALTED" if report.halted else "",
    )
    if report.market_read:
        log.info("read: %s", report.market_read)
    for note in report.notes:
        log.debug("note: %s", note)
