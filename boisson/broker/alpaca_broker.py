"""Alpaca implementation — paper and live share the same code path.

Two venue facts drive the design here:

* US equities accept native bracket orders (entry + stop + target in one shot),
  but only for whole-share quantities and only during a session.
* Alpaca crypto accepts neither brackets nor OCO. Stops for crypto therefore have
  to be enforced locally by the engine, which is why `supports_broker_bracket()`
  exists and why the engine persists its own levels.
"""

from __future__ import annotations

import logging
import math
from functools import lru_cache

from ..models import Account, AssetClass, BrokerPosition, ExecutionResult, Side
from .base import Broker, BrokerError

log = logging.getLogger(__name__)

# Quote currencies Alpaca crypto pairs settle in.
_CRYPTO_QUOTES = ("USD", "USDT", "USDC", "BTC", "ETH")


def normalise_crypto_symbol(symbol: str) -> str:
    """'BTC', 'BTCUSD', 'BTC-USD' -> 'BTC/USD'."""
    s = symbol.upper().strip().replace("-", "").replace("_", "")
    if "/" in symbol:
        return symbol.upper().strip()
    for quote in _CRYPTO_QUOTES:
        if s.endswith(quote) and len(s) > len(quote):
            return f"{s[: -len(quote)]}/{quote}"
    return f"{s}/USD"


class AlpacaBroker(Broker):
    name = "alpaca"

    def __init__(self, api_key: str, secret_key: str, paper: bool = True) -> None:
        from alpaca.data.historical import CryptoHistoricalDataClient, StockHistoricalDataClient
        from alpaca.trading.client import TradingClient

        self.paper = paper
        self.trading = TradingClient(api_key=api_key, secret_key=secret_key, paper=paper)
        self.stock_data = StockHistoricalDataClient(api_key=api_key, secret_key=secret_key)
        self.crypto_data = CryptoHistoricalDataClient(api_key=api_key, secret_key=secret_key)

    # ------------------------------------------------------------- account

    def get_account(self) -> Account:
        acct = self.trading.get_account()
        return Account(
            equity=float(acct.equity or 0),
            cash=float(acct.cash or 0),
            buying_power=float(acct.buying_power or 0),
            currency=acct.currency or "USD",
        )

    def get_positions(self) -> list[BrokerPosition]:
        from alpaca.trading.enums import AssetClass as AlpacaAssetClass

        out: list[BrokerPosition] = []
        for p in self.trading.get_all_positions():
            qty = float(p.qty)
            asset_class = (
                AssetClass.CRYPTO
                if p.asset_class == AlpacaAssetClass.CRYPTO
                else AssetClass.EQUITY
            )
            out.append(
                BrokerPosition(
                    symbol=p.symbol,
                    asset_class=asset_class,
                    side=Side.SHORT if qty < 0 else Side.LONG,
                    qty=abs(qty),
                    entry_price=float(p.avg_entry_price or 0),
                    current_price=float(p.current_price or p.avg_entry_price or 0),
                )
            )
        return out

    # -------------------------------------------------------------- prices

    def get_price(self, symbol: str, asset_class: AssetClass) -> float | None:
        try:
            if asset_class is AssetClass.CRYPTO:
                from alpaca.data.requests import CryptoLatestTradeRequest

                pair = normalise_crypto_symbol(symbol)
                data = self.crypto_data.get_crypto_latest_trade(
                    CryptoLatestTradeRequest(symbol_or_symbols=pair)
                )
                trade = data.get(pair)
                return float(trade.price) if trade else None

            from alpaca.data.requests import StockLatestTradeRequest

            data = self.stock_data.get_stock_latest_trade(
                StockLatestTradeRequest(symbol_or_symbols=symbol)
            )
            trade = data.get(symbol)
            return float(trade.price) if trade else None
        except Exception as exc:
            log.warning("price lookup failed for %s: %s", symbol, exc)
            return None

    # ------------------------------------------------------------- symbols

    @lru_cache(maxsize=512)
    def _asset(self, symbol: str):
        try:
            return self.trading.get_asset(symbol)
        except Exception:
            return None

    def resolve_symbol(self, symbol: str, asset_class: AssetClass) -> str | None:
        candidates = (
            [normalise_crypto_symbol(symbol)]
            if asset_class is AssetClass.CRYPTO
            else [symbol.upper().strip()]
        )
        for candidate in candidates:
            asset = self._asset(candidate)
            if asset is not None and getattr(asset, "tradable", False):
                return candidate
        return None

    def is_fractionable(self, symbol: str) -> bool:
        asset = self._asset(symbol)
        return bool(getattr(asset, "fractionable", False)) if asset else False

    def is_shortable(self, symbol: str) -> bool:
        asset = self._asset(symbol)
        return bool(getattr(asset, "shortable", False)) if asset else False

    # --------------------------------------------------------------- clock

    def is_market_open(self, asset_class: AssetClass) -> bool:
        if asset_class is AssetClass.CRYPTO:
            return True  # crypto trades 24/7
        try:
            return bool(self.trading.get_clock().is_open)
        except Exception as exc:
            log.warning("clock lookup failed: %s", exc)
            return False

    def supports_broker_bracket(self, asset_class: AssetClass, qty: float) -> bool:
        # Alpaca rejects brackets on crypto and on fractional equity quantities.
        return asset_class is AssetClass.EQUITY and float(qty) >= 1 and float(qty).is_integer()

    # -------------------------------------------------------------- orders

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
        from alpaca.trading.enums import OrderClass, OrderSide, TimeInForce
        from alpaca.trading.requests import (
            MarketOrderRequest,
            StopLossRequest,
            TakeProfitRequest,
        )

        order_side = OrderSide.BUY if side is Side.LONG else OrderSide.SELL

        if asset_class is AssetClass.CRYPTO:
            request = MarketOrderRequest(
                symbol=normalise_crypto_symbol(symbol),
                qty=round(qty, 8),
                side=order_side,
                time_in_force=TimeInForce.GTC,
            )
        elif self.supports_broker_bracket(asset_class, qty):
            request = MarketOrderRequest(
                symbol=symbol,
                qty=int(qty),
                side=order_side,
                time_in_force=TimeInForce.DAY,
                order_class=OrderClass.BRACKET,
                take_profit=TakeProfitRequest(limit_price=round(take_profit, 2)),
                stop_loss=StopLossRequest(stop_price=round(stop_loss, 2)),
                extended_hours=False,  # brackets are regular-session only
            )
        else:
            # Fractional equity: plain market order, engine enforces the levels.
            request = MarketOrderRequest(
                symbol=symbol,
                qty=round(qty, 6),
                side=order_side,
                time_in_force=TimeInForce.DAY,
                extended_hours=extended_hours,
            )

        try:
            order = self.trading.submit_order(request)
        except Exception as exc:
            return ExecutionResult(symbol=symbol, ok=False, detail=f"order rejected: {exc}")

        filled_price = float(getattr(order, "filled_avg_price", None) or 0)
        return ExecutionResult(
            symbol=symbol,
            ok=True,
            detail=f"submitted {order.order_class.value if order.order_class else 'simple'}",
            qty=float(getattr(order, "qty", qty) or qty),
            price=filled_price,
            order_id=str(order.id),
        )

    def close_position(self, symbol: str, asset_class: AssetClass) -> ExecutionResult:
        broker_symbol = (
            normalise_crypto_symbol(symbol) if asset_class is AssetClass.CRYPTO else symbol
        )
        try:
            self.cancel_open_orders(broker_symbol)
            order = self.trading.close_position(broker_symbol)
        except Exception as exc:
            return ExecutionResult(symbol=symbol, ok=False, detail=f"close failed: {exc}")
        return ExecutionResult(
            symbol=symbol,
            ok=True,
            detail="close submitted",
            qty=float(getattr(order, "qty", 0) or 0),
            price=float(getattr(order, "filled_avg_price", None) or 0),
            order_id=str(getattr(order, "id", "")),
        )

    def cancel_open_orders(self, symbol: str) -> None:
        from alpaca.trading.enums import QueryOrderStatus
        from alpaca.trading.requests import GetOrdersRequest

        try:
            orders = self.trading.get_orders(
                GetOrdersRequest(status=QueryOrderStatus.OPEN, symbols=[symbol])
            )
            for order in orders:
                try:
                    self.trading.cancel_order_by_id(order.id)
                except Exception as exc:
                    log.debug("cancel %s failed: %s", order.id, exc)
        except Exception as exc:
            log.debug("listing open orders for %s failed: %s", symbol, exc)

    def round_qty(self, symbol: str, asset_class: AssetClass, qty: float) -> float:
        """Snap a raw sizing to something the venue will accept."""
        if asset_class is AssetClass.CRYPTO:
            return math.floor(qty * 1e6) / 1e6
        if self.is_fractionable(symbol):
            return math.floor(qty * 1e3) / 1e3
        return float(math.floor(qty))
