from __future__ import annotations

from types import SimpleNamespace

from boisson.brain.llm import _extract_tool_input, _parse_analysis
from boisson.brain.prompts import build_user_message
from boisson.models import Account, AssetClass, BrokerPosition, ManagedPosition, NewsItem, Side, utcnow


def test_parse_drops_malformed_ideas_but_keeps_good_ones():
    payload = {
        "market_read": "risk-on",
        "ideas": [
            {"symbol": "pfe ", "asset_class": "equity", "action": "buy",
             "confidence": 0.8, "thesis": "approval"},
            {"symbol": "XXX", "asset_class": "equity", "action": "buy",
             "confidence": 4.2, "thesis": "confidence out of range"},
            {"symbol": "YYY", "action": "buy", "confidence": 0.7},  # missing fields
            {"symbol": "BTC", "asset_class": "crypto", "action": "skip",
             "confidence": 0.9, "thesis": "nothing to do"},
        ],
    }
    analysis = _parse_analysis(payload)

    assert [i.symbol for i in analysis.ideas] == ["PFE"]  # skip is dropped too
    assert analysis.ideas[0].asset_class is AssetClass.EQUITY
    assert analysis.market_read == "risk-on"


def test_parse_handles_an_empty_response():
    analysis = _parse_analysis({"market_read": "quiet", "ideas": []})
    assert analysis.ideas == []


def test_extract_tool_input_ignores_text_blocks():
    response = SimpleNamespace(
        content=[
            SimpleNamespace(type="text", text="thinking out loud"),
            SimpleNamespace(type="tool_use", name="submit_analysis", input={"ideas": []}),
        ]
    )
    assert _extract_tool_input(response) == {"ideas": []}

    text_only = SimpleNamespace(content=[SimpleNamespace(type="text", text="hi")])
    assert _extract_tool_input(text_only) is None


def test_prompt_contains_portfolio_state_and_mandate(config):
    account = Account(equity=1000.0, cash=400.0, buying_power=400.0)
    position = BrokerPosition("PFE", AssetClass.EQUITY, Side.LONG, 10, 28.0, 30.0)
    managed = {
        "PFE": ManagedPosition(
            symbol="PFE",
            asset_class=AssetClass.EQUITY,
            side=Side.LONG,
            qty=10,
            entry_price=28.0,
            stop_loss=26.6,
            take_profit=30.8,
            opened_at=utcnow(),
            thesis="phase 3 readout",
        )
    }
    items = [NewsItem("reuters", "OPEC cuts output", "https://x/1", utcnow())]

    message = build_user_message(items, account, [position], managed, config, 1000.0)

    assert "PFE long 10 @ 28.0000" in message
    assert "phase 3 readout" in message
    assert "OPEC cuts output" in message
    assert "[0]" in message                      # headlines are indexed for citation
    assert "NOT allowed" in message              # shorting disabled by default
    assert f"{config.risk.risk_per_trade_pct:.1%}" in message


def test_prompt_handles_a_flat_book_and_no_news(config):
    account = Account(equity=1000.0, cash=1000.0, buying_power=1000.0)
    message = build_user_message([], account, [], {}, config, 1000.0)
    assert "the book is flat" in message
    assert "no new headlines" in message
