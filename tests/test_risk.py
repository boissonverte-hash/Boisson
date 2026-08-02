from __future__ import annotations

from datetime import timedelta

import pytest

from boisson.models import (
    Account,
    AssetClass,
    BrokerPosition,
    ManagedPosition,
    Side,
    TradeIdea,
    utcnow,
)
from boisson.risk import RiskManager


def idea(**kw) -> TradeIdea:
    base = dict(
        symbol="PFE",
        asset_class=AssetClass.EQUITY,
        action="buy",
        confidence=1.0,
        stop_loss_pct=0.05,
        take_profit_pct=0.10,
        thesis="test",
    )
    base.update(kw)
    return TradeIdea(**base)


def position(symbol="AAPL", qty=1.0, price=100.0) -> BrokerPosition:
    return BrokerPosition(
        symbol=symbol,
        asset_class=AssetClass.EQUITY,
        side=Side.LONG,
        qty=qty,
        entry_price=price,
        current_price=price,
    )


def test_sizing_puts_exactly_the_risk_budget_at_the_stop(config, storage, account):
    rm = RiskManager(config, storage)
    # 2% of a 1000 book = 20 risked; a 10% stop on a 50.00 entry = 5.00 per share.
    # Implied notional is 200 (20% of the book), inside the 25% single-position cap,
    # so the risk budget — not a cap — is what determines the size here.
    sizing = rm.evaluate_entry(idea(stop_loss_pct=0.10, take_profit_pct=0.20), 50.0, account, [], {}, "PFE")

    assert sizing.ok, sizing.reason
    assert sizing.qty == pytest.approx(20.0 / 5.00)
    assert sizing.stop_loss == pytest.approx(45.0)
    assert sizing.take_profit == pytest.approx(60.0)
    loss_at_stop = sizing.qty * (sizing.entry_price - sizing.stop_loss)
    assert loss_at_stop == pytest.approx(20.0)


def test_notional_cap_binds_before_risk_budget_on_tight_stops(config, storage, account):
    """A 5% stop with a 2% risk budget implies 40% of the book — the cap must win."""
    rm = RiskManager(config, storage)
    sizing = rm.evaluate_entry(idea(stop_loss_pct=0.05), 50.0, account, [], {}, "PFE")
    assert sizing.ok
    assert sizing.notional == pytest.approx(1000 * 0.25)


def test_confidence_scales_size_down(config, storage, account):
    rm = RiskManager(config, storage)
    full = rm.evaluate_entry(idea(confidence=1.0, stop_loss_pct=0.10), 50.0, account, [], {}, "PFE")
    floor = rm.evaluate_entry(idea(confidence=0.6, stop_loss_pct=0.10), 50.0, account, [], {}, "PFE")
    assert floor.qty == pytest.approx(full.qty * 0.5)


def test_position_notional_cap_binds(config, storage, account):
    rm = RiskManager(config, storage)
    # A 1% stop would want 20/0.5 = 40 shares = 2000, well past the 25% cap of 250.
    sizing = rm.evaluate_entry(idea(stop_loss_pct=0.01), 50.0, account, [], {}, "PFE")
    assert sizing.ok
    assert sizing.notional == pytest.approx(250.0)


def test_gross_exposure_cap_binds(config, storage, account):
    rm = RiskManager(config, storage)
    held = [position(symbol="MSFT", qty=1, price=780.0)]  # 78% of the book already out
    sizing = rm.evaluate_entry(idea(stop_loss_pct=0.01), 50.0, account, held, {}, "PFE")
    assert sizing.ok
    assert sizing.notional == pytest.approx(1000 * 0.80 - 780.0)


def test_gross_exposure_cap_rejects_when_full(config, storage, account):
    rm = RiskManager(config, storage)
    held = [position(symbol="MSFT", qty=1, price=900.0)]
    sizing = rm.evaluate_entry(idea(), 50.0, account, held, {}, "PFE")
    assert not sizing.ok
    assert "gross exposure" in sizing.reason


def test_low_confidence_rejected(config, storage, account):
    rm = RiskManager(config, storage)
    sizing = rm.evaluate_entry(idea(confidence=0.4), 50.0, account, [], {}, "PFE")
    assert not sizing.ok
    assert "confidence" in sizing.reason


def test_short_rejected_unless_enabled(config, storage, account):
    rm = RiskManager(config, storage)
    assert not rm.evaluate_entry(idea(action="short"), 50.0, account, [], {}, "PFE").ok
    config.risk.allow_short = True
    sizing = rm.evaluate_entry(idea(action="short"), 50.0, account, [], {}, "PFE")
    assert sizing.ok
    assert sizing.stop_loss > sizing.entry_price > sizing.take_profit


def test_duplicate_symbol_rejected(config, storage, account):
    rm = RiskManager(config, storage)
    held = [position(symbol="PFE", qty=1, price=50.0)]
    assert not rm.evaluate_entry(idea(), 50.0, account, held, {}, "PFE").ok


def test_position_cap_rejected(config, storage, account):
    rm = RiskManager(config, storage)
    held = [position(symbol=s, qty=0.01, price=10.0) for s in ("A", "B", "C")]
    sizing = rm.evaluate_entry(idea(), 50.0, account, held, {}, "PFE")
    assert not sizing.ok
    assert "position cap" in sizing.reason


def test_denylist_and_allowlist(config, storage, account):
    rm = RiskManager(config, storage)
    config.universe.denylist = ["PFE"]
    assert "denylist" in rm.evaluate_entry(idea(), 50.0, account, [], {}, "PFE").reason
    config.universe.denylist = []
    config.universe.allowlist = ["AAPL"]
    assert "allowlist" in rm.evaluate_entry(idea(), 50.0, account, [], {}, "PFE").reason


def test_penny_stock_floor(config, storage, account):
    rm = RiskManager(config, storage)
    assert not rm.evaluate_entry(idea(), 1.5, account, [], {}, "PFE").ok


def test_stop_is_clamped_to_bounds(config, storage, account):
    rm = RiskManager(config, storage)
    wild = rm.evaluate_entry(idea(stop_loss_pct=0.9, take_profit_pct=1.0), 100.0, account, [], {}, "PFE")
    assert wild.stop_loss == pytest.approx(100 * (1 - config.risk.max_stop_pct))


def test_take_profit_floor_enforces_reward_over_risk(config, storage, account):
    rm = RiskManager(config, storage)
    # Model asks for a target smaller than the stop; the floor lifts it to 1.2R.
    sizing = rm.evaluate_entry(idea(stop_loss_pct=0.10, take_profit_pct=0.02), 100.0, account, [], {}, "PFE")
    assert sizing.reward_risk == pytest.approx(1.2, rel=1e-3)


def test_cooldown_blocks_re_entry(config, storage, account):
    config.risk.symbol_cooldown_minutes = 60
    rm = RiskManager(config, storage)
    storage.log_trade("PFE", "long", "open", 1, 50.0)
    assert "cooldown" in rm.evaluate_entry(idea(), 50.0, account, [], {}, "PFE").reason


def test_daily_loss_halts_entries(config, storage):
    rm = RiskManager(config, storage)
    storage.record_equity(1000.0)
    sunk = Account(equity=900.0, cash=900.0, buying_power=900.0)
    breached, drawdown = rm.daily_loss_breached(sunk)
    assert breached and drawdown == pytest.approx(0.10)
    assert "daily loss" in rm.evaluate_entry(idea(), 50.0, sunk, [], {}, "PFE").reason


def test_book_equity_never_exceeds_allocation_or_account(config, storage):
    rm = RiskManager(config, storage)
    rich = Account(equity=50_000.0, cash=50_000.0, buying_power=50_000.0)
    assert rm.book_equity(rich, []) == pytest.approx(1000.0)

    storage.log_trade("X", "long", "close", 1, 10.0, pnl=150.0)
    assert rm.book_equity(rich, []) == pytest.approx(1150.0)

    small = Account(equity=400.0, cash=400.0, buying_power=400.0)
    assert rm.book_equity(small, []) == pytest.approx(400.0)


def managed(**kw) -> ManagedPosition:
    base = dict(
        symbol="PFE",
        asset_class=AssetClass.EQUITY,
        side=Side.LONG,
        qty=10,
        entry_price=100.0,
        stop_loss=95.0,
        take_profit=110.0,
        opened_at=utcnow(),
        peak_price=100.0,
    )
    base.update(kw)
    return ManagedPosition(**base)


def test_exit_reasons(config, storage):
    rm = RiskManager(config, storage)
    pos = managed()
    assert rm.exit_reason(pos, 94.0) == "stop_loss"
    assert rm.exit_reason(pos, 111.0) == "take_profit"
    assert rm.exit_reason(pos, 102.0) is None

    stale = managed(opened_at=utcnow() - timedelta(hours=200))
    assert rm.exit_reason(stale, 102.0) == "max_holding_time"


def test_short_exit_reasons_are_mirrored(config, storage):
    rm = RiskManager(config, storage)
    pos = managed(side=Side.SHORT, stop_loss=105.0, take_profit=90.0)
    assert rm.exit_reason(pos, 106.0) == "stop_loss"
    assert rm.exit_reason(pos, 89.0) == "take_profit"
    assert rm.exit_reason(pos, 100.0) is None


def test_breakeven_arms_and_trailing_ratchets(config, storage):
    config.risk.trailing_stop_pct = 0.02
    rm = RiskManager(config, storage)
    pos = managed()

    rm.update_trailing(pos, 101.0)
    assert not pos.breakeven_armed
    assert pos.stop_loss == pytest.approx(95.0)

    rm.update_trailing(pos, 104.0)  # +4% clears the 3% trigger
    assert pos.breakeven_armed
    assert pos.stop_loss == pytest.approx(104.0 * 0.98)

    rm.update_trailing(pos, 110.0)
    assert pos.stop_loss == pytest.approx(110.0 * 0.98)

    # A pullback must never loosen the stop.
    rm.update_trailing(pos, 105.0)
    assert pos.stop_loss == pytest.approx(110.0 * 0.98)
