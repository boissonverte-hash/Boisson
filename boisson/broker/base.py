"""Broker interface. The engine only ever talks to this."""

from __future__ import annotations

from abc import ABC, abstractmethod

from ..models import Account, AssetClass, BrokerPosition, ExecutionResult, Side


class BrokerError(RuntimeError):
    pass


class Broker(ABC):
    name: str = "broker"

    @abstractmethod
    def get_account(self) -> Account: ...

    @abstractmethod
    def get_positions(self) -> list[BrokerPosition]: ...

    @abstractmethod
    def get_price(self, symbol: str, asset_class: AssetClass) -> float | None:
        """Latest traded price, or None if unavailable."""

    @abstractmethod
    def resolve_symbol(self, symbol: str, asset_class: AssetClass) -> str | None:
        """Map a model-supplied ticker to a tradable broker symbol, or None."""

    @abstractmethod
    def is_market_open(self, asset_class: AssetClass) -> bool: ...

    @abstractmethod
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
        """Enter a position. Attaches a broker-side bracket when the venue supports it."""

    @abstractmethod
    def close_position(self, symbol: str, asset_class: AssetClass) -> ExecutionResult: ...

    @abstractmethod
    def cancel_open_orders(self, symbol: str) -> None: ...

    def supports_broker_bracket(self, asset_class: AssetClass, qty: float) -> bool:
        """Whether open_position() will attach real stop/target orders at the venue."""
        return False

    def round_qty(self, symbol: str, asset_class: AssetClass, qty: float) -> float:
        """Snap a raw sizing to a quantity the venue will accept."""
        return round(qty, 8 if asset_class is AssetClass.CRYPTO else 4)
