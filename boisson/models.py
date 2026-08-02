"""Core data structures shared between the news layer, the brain and the broker."""

from __future__ import annotations

import hashlib
from dataclasses import dataclass, field
from datetime import datetime, timezone
from enum import Enum
from typing import Literal

from pydantic import BaseModel, Field, field_validator


def utcnow() -> datetime:
    return datetime.now(timezone.utc)


class AssetClass(str, Enum):
    EQUITY = "equity"
    CRYPTO = "crypto"


class Side(str, Enum):
    LONG = "long"
    SHORT = "short"


@dataclass(slots=True)
class NewsItem:
    """One headline from any source, normalised."""

    source: str
    headline: str
    url: str
    published_at: datetime
    summary: str = ""
    symbols: list[str] = field(default_factory=list)

    @property
    def uid(self) -> str:
        """Stable id used for deduplication across restarts."""
        basis = (self.url or f"{self.source}|{self.headline}").strip().lower()
        return hashlib.sha256(basis.encode("utf-8")).hexdigest()[:32]

    def age_minutes(self, now: datetime | None = None) -> float:
        now = now or utcnow()
        published = self.published_at
        if published.tzinfo is None:
            published = published.replace(tzinfo=timezone.utc)
        return (now - published).total_seconds() / 60.0

    def to_prompt_line(self, index: int) -> str:
        tags = f" [{', '.join(self.symbols)}]" if self.symbols else ""
        summary = self.summary.strip().replace("\n", " ")
        if len(summary) > 400:
            summary = summary[:400] + "…"
        stamp = self.published_at.astimezone(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
        line = f"[{index}] ({self.source}, {stamp}){tags} {self.headline.strip()}"
        if summary:
            line += f"\n     {summary}"
        return line


class TradeIdea(BaseModel):
    """A single actionable proposal returned by the model."""

    symbol: str
    asset_class: AssetClass
    action: Literal["buy", "short", "close", "skip"]
    confidence: float = Field(ge=0.0, le=1.0)
    stop_loss_pct: float | None = Field(default=None, gt=0, lt=1)
    take_profit_pct: float | None = Field(default=None, gt=0, lt=10)
    horizon_hours: float | None = Field(default=None, gt=0)
    thesis: str = ""
    news_indexes: list[int] = Field(default_factory=list)

    @field_validator("symbol")
    @classmethod
    def _normalise_symbol(cls, v: str) -> str:
        return v.strip().upper().replace(" ", "")


class Analysis(BaseModel):
    """Full model response for one cycle."""

    market_read: str = ""
    ideas: list[TradeIdea] = Field(default_factory=list)


@dataclass(slots=True)
class BrokerPosition:
    symbol: str
    asset_class: AssetClass
    side: Side
    qty: float
    entry_price: float
    current_price: float

    @property
    def notional(self) -> float:
        return abs(self.qty) * self.current_price

    @property
    def unrealised_pnl(self) -> float:
        delta = self.current_price - self.entry_price
        if self.side is Side.SHORT:
            delta = -delta
        return delta * abs(self.qty)

    @property
    def unrealised_pct(self) -> float:
        if self.entry_price == 0:
            return 0.0
        pct = (self.current_price - self.entry_price) / self.entry_price
        return -pct if self.side is Side.SHORT else pct


@dataclass(slots=True)
class Account:
    equity: float
    cash: float
    buying_power: float
    currency: str = "USD"


@dataclass(slots=True)
class ManagedPosition:
    """Our own record of a position, including levels the broker cannot hold for us."""

    symbol: str
    asset_class: AssetClass
    side: Side
    qty: float
    entry_price: float
    stop_loss: float
    take_profit: float
    opened_at: datetime
    thesis: str = ""
    broker_managed: bool = False
    peak_price: float = 0.0
    breakeven_armed: bool = False
    order_id: str = ""

    def stop_hit(self, price: float) -> bool:
        return price <= self.stop_loss if self.side is Side.LONG else price >= self.stop_loss

    def target_hit(self, price: float) -> bool:
        return price >= self.take_profit if self.side is Side.LONG else price <= self.take_profit


@dataclass(slots=True)
class ExecutionResult:
    symbol: str
    ok: bool
    detail: str
    qty: float = 0.0
    price: float = 0.0
    order_id: str = ""
