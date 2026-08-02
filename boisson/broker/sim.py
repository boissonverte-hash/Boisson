"""Fully offline broker simulator.

Used by `--mode sim` and by the test suite. It needs no credentials: prices come
from a seeded random walk unless a real price function is injected. Fills are
immediate at the current price with configurable slippage and fees, so the
engine's sizing, stop and target logic can be exercised end to end without
touching a venue.
"""

from __future__ import annotations

import json
import random
from pathlib import Path
from typing import Callable

from ..models import Account, AssetClass, BrokerPosition, ExecutionResult, Side, utcnow
from .base import Broker

PriceFn = Callable[[str, AssetClass], float | None]

_SEED_PRICES = {
    "BTC/USD": 68000.0, "ETH/USD": 3500.0, "SOL/USD": 150.0,
    "AAPL": 220.0, "MSFT": 420.0, "NVDA": 120.0, "TSLA": 250.0,
    "PFE": 28.0, "MRNA": 110.0, "LLY": 900.0, "XOM": 115.0,
}


class SyntheticPrices:
    """Deterministic-per-symbol random walk, so sim runs are reproducible per seed."""

    def __init__(self, seed: int = 7, vol: float = 0.004) -> None:
        self.vol = vol
        self._rng = random.Random(seed)
        self._last: dict[str, float] = dict(_SEED_PRICES)

    def __call__(self, symbol: str, asset_class: AssetClass) -> float | None:
        base = self._last.get(symbol)
        if base is None:
            base = 50.0 + self._rng.random() * 200.0
        vol = self.vol * (2.5 if asset_class is AssetClass.CRYPTO else 1.0)
        base *= 1.0 + self._rng.gauss(0.0, vol)
        base = max(base, 0.01)
        self._last[symbol] = base
        return round(base, 6)

    def set(self, symbol: str, price: float) -> None:
        self._last[symbol] = price


class SimBroker(Broker):
    name = "sim"

    def __init__(
        self,
        starting_cash: float = 1000.0,
        price_fn: PriceFn | None = None,
        state_file: str | Path | None = None,
        slippage_bps: float = 5.0,
        fee_bps: float = 2.0,
    ) -> None:
        self.price_fn = price_fn or SyntheticPrices()
        self.slippage_bps = slippage_bps
        self.fee_bps = fee_bps
        self.state_file = Path(state_file) if state_file else None
        self.cash = starting_cash
        self.realised = 0.0
        self._positions: dict[str, BrokerPosition] = {}
        self._load()

    # --------------------------------------------------------------- state

    def _load(self) -> None:
        if not self.state_file or not self.state_file.exists():
            return
        try:
            blob = json.loads(self.state_file.read_text())
        except (OSError, json.JSONDecodeError):
            return
        self.cash = blob.get("cash", self.cash)
        self.realised = blob.get("realised", 0.0)
        for row in blob.get("positions", []):
            self._positions[row["symbol"]] = BrokerPosition(
                symbol=row["symbol"],
                asset_class=AssetClass(row["asset_class"]),
                side=Side(row["side"]),
                qty=row["qty"],
                entry_price=row["entry_price"],
                current_price=row["current_price"],
            )

    def _save(self) -> None:
        if not self.state_file:
            return
        self.state_file.parent.mkdir(parents=True, exist_ok=True)
        self.state_file.write_text(
            json.dumps(
                {
                    "cash": self.cash,
                    "realised": self.realised,
                    "updated_at": utcnow().isoformat(),
                    "positions": [
                        {
                            "symbol": p.symbol,
                            "asset_class": p.asset_class.value,
                            "side": p.side.value,
                            "qty": p.qty,
                            "entry_price": p.entry_price,
                            "current_price": p.current_price,
                        }
                        for p in self._positions.values()
                    ],
                },
                indent=2,
            )
        )

    # ------------------------------------------------------------- account

    def _refresh_prices(self) -> None:
        for pos in self._positions.values():
            price = self.price_fn(pos.symbol, pos.asset_class)
            if price:
                pos.current_price = price

    def get_account(self) -> Account:
        self._refresh_prices()
        market_value = sum(p.notional for p in self._positions.values())
        equity = self.cash + market_value
        return Account(equity=equity, cash=self.cash, buying_power=self.cash, currency="USD")

    def get_positions(self) -> list[BrokerPosition]:
        self._refresh_prices()
        return list(self._positions.values())

    def get_price(self, symbol: str, asset_class: AssetClass) -> float | None:
        return self.price_fn(symbol, asset_class)

    def resolve_symbol(self, symbol: str, asset_class: AssetClass) -> str | None:
        if asset_class is AssetClass.CRYPTO:
            from .alpaca_broker import normalise_crypto_symbol

            return normalise_crypto_symbol(symbol)
        return symbol.upper().strip()

    def is_market_open(self, asset_class: AssetClass) -> bool:
        return True

    def supports_broker_bracket(self, asset_class: AssetClass, qty: float) -> bool:
        return False  # the simulator makes the engine do the work, which is the point

    def round_qty(self, symbol: str, asset_class: AssetClass, qty: float) -> float:
        return round(qty, 8 if asset_class is AssetClass.CRYPTO else 4)

    # -------------------------------------------------------------- orders

    def _fill_price(self, price: float, side: Side, opening: bool) -> float:
        adverse = (side is Side.LONG) == opening
        drift = self.slippage_bps / 10_000.0
        return price * (1 + drift) if adverse else price * (1 - drift)

    def open_position(
        self,
        symbol: str,
        asset_class: AssetClass,
        side: Side,
        qty: float,
        stop_loss: float,
        take_profit: float,
        extended_hours: bool = False,
    ) -> ExecutionResult:
        price = self.get_price(symbol, asset_class)
        if not price:
            return ExecutionResult(symbol=symbol, ok=False, detail="no price")
        if symbol in self._positions:
            return ExecutionResult(symbol=symbol, ok=False, detail="already open")

        fill = self._fill_price(price, side, opening=True)
        cost = fill * qty
        fee = cost * self.fee_bps / 10_000.0
        if cost + fee > self.cash:
            return ExecutionResult(symbol=symbol, ok=False, detail="insufficient cash")

        self.cash -= cost + fee
        self._positions[symbol] = BrokerPosition(
            symbol=symbol,
            asset_class=asset_class,
            side=side,
            qty=qty,
            entry_price=fill,
            current_price=fill,
        )
        self._save()
        return ExecutionResult(
            symbol=symbol, ok=True, detail="sim fill", qty=qty, price=fill,
            order_id=f"sim-{symbol}-{int(utcnow().timestamp())}",
        )

    def close_position(self, symbol: str, asset_class: AssetClass) -> ExecutionResult:
        pos = self._positions.get(symbol)
        if not pos:
            return ExecutionResult(symbol=symbol, ok=False, detail="no position")
        price = self.get_price(symbol, asset_class) or pos.current_price
        fill = self._fill_price(price, pos.side, opening=False)
        proceeds = fill * pos.qty
        fee = proceeds * self.fee_bps / 10_000.0
        pnl = (fill - pos.entry_price) * pos.qty
        if pos.side is Side.SHORT:
            pnl = -pnl
        self.cash += proceeds - fee
        self.realised += pnl - fee
        del self._positions[symbol]
        self._save()
        return ExecutionResult(
            symbol=symbol, ok=True, detail="sim close", qty=pos.qty, price=fill
        )

    def cancel_open_orders(self, symbol: str) -> None:
        return None
