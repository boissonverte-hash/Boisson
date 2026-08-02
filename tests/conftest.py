from __future__ import annotations

import sys
from pathlib import Path

import pytest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from boisson.config import Config, LLMConfig, NewsConfig, RiskConfig, UniverseConfig  # noqa: E402
from boisson.models import Account, Analysis  # noqa: E402
from boisson.storage import Storage  # noqa: E402


@pytest.fixture
def config(tmp_path) -> Config:
    return Config(
        mode="sim",
        allocation=1000.0,
        data_dir=tmp_path,
        cycle_seconds=60,
        risk=RiskConfig(
            risk_per_trade_pct=0.02,
            max_position_pct=0.25,
            max_gross_exposure_pct=0.80,
            max_open_positions=3,
            max_daily_loss_pct=0.06,
            min_confidence=0.6,
            min_order_notional=5.0,
            symbol_cooldown_minutes=0,
            breakeven_trigger_pct=0.03,
        ),
        universe=UniverseConfig(),
        news=NewsConfig(rss_feeds=[], use_alpaca_news=False),
        llm=LLMConfig(),
        anthropic_api_key="test",
    )


@pytest.fixture
def storage(tmp_path) -> Storage:
    store = Storage(tmp_path / "test.db")
    yield store
    store.close()


@pytest.fixture
def account() -> Account:
    return Account(equity=1000.0, cash=1000.0, buying_power=1000.0)


class FakeBrain:
    """Returns a canned analysis; records what it was asked."""

    def __init__(self, analysis: Analysis | None = None) -> None:
        self.analysis = analysis or Analysis(market_read="quiet", ideas=[])
        self.calls: list[dict] = []

    def analyse(self, items, account, positions, managed, book_equity):
        self.calls.append(
            {
                "items": items,
                "positions": list(positions),
                "book_equity": book_equity,
            }
        )
        return self.analysis


class FakeNews:
    def __init__(self, items=None) -> None:
        self.items = items or []

    def collect(self):
        out, self.items = self.items, []
        return out
