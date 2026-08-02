from __future__ import annotations

from datetime import timedelta

import pytest

from boisson.broker.alpaca_broker import normalise_crypto_symbol
from boisson.broker.sim import SimBroker
from boisson.engine import Engine
from boisson.models import (
    Analysis,
    AssetClass,
    ManagedPosition,
    NewsItem,
    Side,
    TradeIdea,
    utcnow,
)
from conftest import FakeBrain, FakeNews


class FixedPrices:
    def __init__(self, **prices: float) -> None:
        self.prices = dict(prices)

    def __call__(self, symbol, asset_class):
        return self.prices.get(symbol)

    def set(self, symbol: str, price: float) -> None:
        self.prices[symbol] = price


def headline(text="FDA approves a new remedy") -> NewsItem:
    return NewsItem("test", text, "https://example.com/a", utcnow())


def buy_idea(symbol="BTC", asset_class=AssetClass.CRYPTO, **kw) -> TradeIdea:
    base = dict(
        symbol=symbol,
        asset_class=asset_class,
        action="buy",
        confidence=0.9,
        stop_loss_pct=0.10,
        take_profit_pct=0.20,
        thesis="spot ETF inflows accelerating",
    )
    base.update(kw)
    return TradeIdea(**base)


def make_engine(config, storage, prices, ideas=None, news=None):
    broker = SimBroker(starting_cash=config.allocation, price_fn=prices)
    brain = FakeBrain(Analysis(market_read="test", ideas=ideas or []))
    engine = Engine(
        config,
        broker=broker,
        brain=brain,
        storage=storage,
        aggregator=FakeNews(news if news is not None else [headline()]),
    )
    return engine, broker, brain


# --------------------------------------------------------------- full loop


def test_entry_is_sized_and_persisted_with_levels(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, broker, _ = make_engine(config, storage, prices, ideas=[buy_idea()])

    report = engine.run_cycle()

    assert len(report.entries) == 1, report.rejections
    positions = broker.get_positions()
    assert len(positions) == 1
    assert positions[0].symbol == "BTC/USD"

    managed = storage.get_positions()["BTC/USD"]
    entry = managed.entry_price
    assert managed.stop_loss == pytest.approx(entry * 0.90)
    assert managed.take_profit == pytest.approx(entry * 1.20)
    # 2% of 1000 scaled by 0.875 for 0.9 confidence, over a 10-point stop.
    assert managed.qty == pytest.approx(17.5 / (entry * 0.10), rel=1e-3)
    assert storage.recent_trades()[0]["event"] == "open"


def test_stop_loss_closes_the_position_on_the_next_cycle(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, broker, brain = make_engine(config, storage, prices, ideas=[buy_idea()])
    engine.run_cycle()
    assert broker.get_positions()

    prices.set("BTC/USD", 85.0)
    brain.analysis = Analysis(ideas=[])
    engine.news.items = []

    report = engine.run_cycle()

    assert any("stop_loss" in line for line in report.exits), report.exits
    assert broker.get_positions() == []
    assert storage.get_positions() == {}
    assert storage.realised_pnl_total() < 0


def test_take_profit_closes_and_books_a_gain(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, broker, brain = make_engine(config, storage, prices, ideas=[buy_idea()])
    engine.run_cycle()

    prices.set("BTC/USD", 130.0)
    brain.analysis = Analysis(ideas=[])
    engine.news.items = []
    report = engine.run_cycle()

    assert any("take_profit" in line for line in report.exits), report.exits
    assert storage.realised_pnl_total() > 0


def test_max_holding_time_forces_an_exit(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, broker, brain = make_engine(config, storage, prices, ideas=[buy_idea()])
    engine.run_cycle()

    stale = storage.get_positions()["BTC/USD"]
    stale.opened_at = utcnow() - timedelta(hours=config.risk.max_holding_hours + 1)
    storage.delete_position(stale.symbol)  # opened_at is immutable on upsert
    storage.upsert_position(stale)

    brain.analysis = Analysis(ideas=[])
    engine.news.items = []
    report = engine.run_cycle()

    assert any("max_holding_time" in line for line in report.exits), report.exits


def test_model_close_action_exits(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, broker, brain = make_engine(config, storage, prices, ideas=[buy_idea()])
    engine.run_cycle()

    brain.analysis = Analysis(
        ideas=[
            TradeIdea(
                symbol="BTC",
                asset_class=AssetClass.CRYPTO,
                action="close",
                confidence=0.8,
                thesis="thesis invalidated",
            )
        ]
    )
    engine.news.items = [headline("Crypto ETF outflows accelerate")]
    report = engine.run_cycle()

    assert any("model_exit" in line for line in report.exits), report.exits
    assert broker.get_positions() == []


def test_second_entry_in_the_same_symbol_is_rejected(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, _, brain = make_engine(config, storage, prices, ideas=[buy_idea()])
    engine.run_cycle()

    engine.news.items = [headline("More bullish crypto news")]
    report = engine.run_cycle()

    assert not report.entries
    assert any("already holding" in r for r in report.rejections), report.rejections


def test_analysis_is_skipped_when_there_is_no_news(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, _, brain = make_engine(config, storage, prices, ideas=[buy_idea()], news=[])

    report = engine.run_cycle()

    assert brain.calls == []
    assert "no new headlines" in " ".join(report.notes)


def test_positions_are_reviewed_periodically_without_news(config, storage):
    config.position_review_cycles = 2
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, _, brain = make_engine(config, storage, prices, ideas=[buy_idea()])

    engine.run_cycle()          # cycle 1: news present, entry taken
    engine.news.items = []
    calls_before = len(brain.calls)
    brain.analysis = Analysis(ideas=[])
    engine.run_cycle()          # cycle 2: no news, but review is due

    assert len(brain.calls) == calls_before + 1


# ------------------------------------------------------------- protections


def test_daily_loss_limit_halts_and_flattens(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, broker, brain = make_engine(config, storage, prices, ideas=[buy_idea()])
    engine.run_cycle()
    assert broker.get_positions()

    # Anchor the day's opening equity high, then crater the book.
    storage.record_equity(1000.0)
    prices.set("BTC/USD", 99.0)
    engine.news.items = []
    brain.analysis = Analysis(ideas=[])
    broker.cash -= 100.0  # simulate losses elsewhere in the book

    report = engine.run_cycle()

    assert report.halted
    assert broker.get_positions() == []
    assert storage.get_kv("halted_day") == utcnow().strftime("%Y-%m-%d")

    # Once halted for the day, later cycles take no new risk.
    engine.news.items = [headline()]
    brain.analysis = Analysis(ideas=[buy_idea(symbol="ETH")])
    assert engine.run_cycle().entries == []


def test_halt_file_blocks_entries_but_still_protects_positions(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, broker, brain = make_engine(config, storage, prices, ideas=[buy_idea()])
    engine.run_cycle()

    config.halt_file.write_text("halted")
    prices.set("BTC/USD", 85.0)
    brain.analysis = Analysis(ideas=[buy_idea(symbol="ETH")])
    engine.news.items = [headline()]

    report = engine.run_cycle()

    assert report.halted
    assert report.entries == []
    # The stop still fired: halting stops new risk, it does not abandon open risk.
    assert any("stop_loss" in line for line in report.exits), report.exits


def test_untracked_broker_position_is_adopted_with_a_stop(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, broker, _ = make_engine(config, storage, prices, news=[])
    broker.open_position("BTC/USD", AssetClass.CRYPTO, Side.LONG, 1.0, 0, 0)

    engine.run_cycle()

    adopted = storage.get_positions()["BTC/USD"]
    assert adopted.stop_loss == pytest.approx(adopted.entry_price * (1 - config.risk.default_stop_pct))
    assert "adopted" in adopted.thesis


def test_position_closed_outside_the_engine_is_reconciled(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, broker, _ = make_engine(config, storage, prices, news=[])
    storage.upsert_position(
        ManagedPosition(
            symbol="BTC/USD",
            asset_class=AssetClass.CRYPTO,
            side=Side.LONG,
            qty=1.0,
            entry_price=90.0,
            stop_loss=80.0,
            take_profit=120.0,
            opened_at=utcnow(),
        )
    )

    report = engine.run_cycle()

    assert storage.get_positions() == {}
    assert any("reconciled" in line for line in report.exits)
    assert storage.realised_pnl_total() == pytest.approx(10.0)


def test_unknown_price_does_not_close_a_position(config, storage):
    prices = FixedPrices(**{"BTC/USD": 100.0})
    engine, broker, brain = make_engine(config, storage, prices, ideas=[buy_idea()])
    engine.run_cycle()

    del prices.prices["BTC/USD"]
    engine.news.items = []
    brain.analysis = Analysis(ideas=[])
    report = engine.run_cycle()

    assert storage.get_positions()  # still held, not liquidated on missing data
    assert any("no price" in note for note in report.notes)


# ------------------------------------------------------------ sim broker


def test_sim_broker_accounting(config, storage):
    prices = FixedPrices(AAPL=100.0)
    broker = SimBroker(starting_cash=1000.0, price_fn=prices, slippage_bps=0, fee_bps=0)

    result = broker.open_position("AAPL", AssetClass.EQUITY, Side.LONG, 5, 90.0, 120.0)
    assert result.ok
    assert broker.cash == pytest.approx(500.0)
    assert broker.get_account().equity == pytest.approx(1000.0)

    prices.set("AAPL", 110.0)
    assert broker.get_account().equity == pytest.approx(1050.0)

    broker.close_position("AAPL", AssetClass.EQUITY)
    assert broker.cash == pytest.approx(1050.0)
    assert broker.realised == pytest.approx(50.0)
    assert broker.get_positions() == []


def test_sim_broker_refuses_to_overspend(config, storage):
    broker = SimBroker(starting_cash=100.0, price_fn=FixedPrices(AAPL=100.0))
    result = broker.open_position("AAPL", AssetClass.EQUITY, Side.LONG, 5, 90.0, 120.0)
    assert not result.ok
    assert "insufficient" in result.detail


def test_sim_broker_state_survives_a_restart(config, storage, tmp_path):
    state = tmp_path / "sim.json"
    prices = FixedPrices(AAPL=100.0)
    first = SimBroker(starting_cash=1000.0, price_fn=prices, state_file=state)
    first.open_position("AAPL", AssetClass.EQUITY, Side.LONG, 2, 90.0, 120.0)

    revived = SimBroker(starting_cash=1000.0, price_fn=prices, state_file=state)
    assert [p.symbol for p in revived.get_positions()] == ["AAPL"]
    assert revived.cash == pytest.approx(first.cash)


@pytest.mark.parametrize(
    "raw,expected",
    [
        ("BTC", "BTC/USD"),
        ("btc", "BTC/USD"),
        ("BTCUSD", "BTC/USD"),
        ("BTC-USD", "BTC/USD"),
        ("BTC/USD", "BTC/USD"),
        ("ETHUSDT", "ETH/USDT"),
        ("SOL", "SOL/USD"),
    ],
)
def test_crypto_symbol_normalisation(raw, expected):
    assert normalise_crypto_symbol(raw) == expected
