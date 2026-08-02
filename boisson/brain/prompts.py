"""Prompt construction and the tool schema that forces structured output."""

from __future__ import annotations

from datetime import timezone

from ..config import Config
from ..models import Account, BrokerPosition, ManagedPosition, NewsItem, utcnow

SYSTEM_PROMPT = """\
You are the analysis engine of an automated trading system. You receive a batch of \
fresh news headlines (geopolitics, macro, corporate, crypto) together with the \
current state of a small dedicated portfolio. Your job is to convert news into \
concrete, tradable decisions.

How to think:
1. For each headline, ask what changes in expected cash flows, risk premia, supply \
or demand — and for WHICH specific listed instrument. "Markets are nervous" is not \
tradable. "Regulator approved X's drug, X is a $2B-revenue company" is.
2. Prefer second-order effects only when they are tight and obvious (a chip export \
ban hits named chipmakers; an OPEC cut hits oil majors and energy ETFs).
3. Discard anything already priced in, anything hours old and widely covered, and \
anything whose link to a specific ticker requires more than one speculative step.
4. Size your conviction honestly in `confidence`. It is the main input to position \
sizing downstream — inflated confidence directly means oversized positions.
5. Set `stop_loss_pct` from where the thesis would be proven wrong and from the \
instrument's own volatility, not from a habit. A large-cap on an earnings beat is \
not a microcap on a rumour, and crypto is not an equity.
6. Set `take_profit_pct` from the size of the move the news can plausibly produce. \
The system rejects targets paying less than 1.2x the risk.

Rules:
- Only liquid instruments: US-listed equities and ETFs, or major crypto pairs.
- `symbol` must be the real exchange ticker (AAPL, PFE, XLE) or a crypto base \
symbol (BTC, ETH, SOL). Never invent a ticker. If you are unsure a ticker exists, \
do not emit the idea.
- Reference the headline indexes that justify each idea in `news_indexes`.
- Emit `close` for an open position whose thesis is dead, or that the news now \
contradicts. You may emit `close` even with no news about it.
- Emit nothing rather than something weak. Most cycles should produce zero ideas. \
An empty list is a valid, common, and correct answer.
- Never propose a symbol already held unless the action is `close`.

You must answer with the `submit_analysis` tool and nothing else.\
"""

ANALYSIS_TOOL = {
    "name": "submit_analysis",
    "description": "Submit the trading decisions for this cycle.",
    "input_schema": {
        "type": "object",
        "properties": {
            "market_read": {
                "type": "string",
                "description": "Two sentences at most on what this batch of news means overall.",
            },
            "ideas": {
                "type": "array",
                "description": "Actionable decisions. Empty when nothing is worth trading.",
                "items": {
                    "type": "object",
                    "properties": {
                        "symbol": {
                            "type": "string",
                            "description": "Exchange ticker (AAPL) or crypto base symbol (BTC).",
                        },
                        "asset_class": {
                            "type": "string",
                            "enum": ["equity", "crypto"],
                        },
                        "action": {
                            "type": "string",
                            "enum": ["buy", "short", "close", "skip"],
                        },
                        "confidence": {
                            "type": "number",
                            "description": "0-1. Honest probability the thesis plays out.",
                        },
                        "stop_loss_pct": {
                            "type": "number",
                            "description": "Stop distance as a fraction of entry, e.g. 0.04 for 4%.",
                        },
                        "take_profit_pct": {
                            "type": "number",
                            "description": "Target distance as a fraction of entry, e.g. 0.09 for 9%.",
                        },
                        "horizon_hours": {
                            "type": "number",
                            "description": "How long the thesis needs to play out.",
                        },
                        "thesis": {
                            "type": "string",
                            "description": "One or two sentences: the causal link from news to price.",
                        },
                        "news_indexes": {
                            "type": "array",
                            "items": {"type": "integer"},
                            "description": "Indexes of the headlines this rests on.",
                        },
                    },
                    "required": ["symbol", "asset_class", "action", "confidence", "thesis"],
                },
            },
        },
        "required": ["market_read", "ideas"],
    },
}


def _positions_block(
    positions: list[BrokerPosition], managed: dict[str, ManagedPosition]
) -> str:
    if not positions:
        return "  (none — the book is flat)"
    lines = []
    now = utcnow()
    for p in positions:
        m = managed.get(p.symbol)
        age = f"{(now - m.opened_at).total_seconds() / 3600:.1f}h" if m else "?"
        levels = f"stop {m.stop_loss:.4f} / target {m.take_profit:.4f}" if m else "no tracked levels"
        thesis = f' — entered on: "{m.thesis}"' if m and m.thesis else ""
        lines.append(
            f"  {p.symbol} {p.side.value} {p.qty:g} @ {p.entry_price:.4f}"
            f" | now {p.current_price:.4f} ({p.unrealised_pct:+.2%})"
            f" | {levels} | held {age}{thesis}"
        )
    return "\n".join(lines)


def build_user_message(
    items: list[NewsItem],
    account: Account,
    positions: list[BrokerPosition],
    managed: dict[str, ManagedPosition],
    config: Config,
    book_equity: float,
) -> str:
    now = utcnow().astimezone(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    slots = max(0, config.risk.max_open_positions - len(positions))
    classes = []
    if config.universe.trade_equities:
        classes.append("US equities/ETFs")
    if config.universe.trade_crypto:
        classes.append("crypto")

    news_block = (
        "\n".join(item.to_prompt_line(i) for i, item in enumerate(items))
        if items
        else "  (no new headlines this cycle — review open positions only)"
    )

    allow = ", ".join(config.universe.allowlist) if config.universe.allowlist else "no restriction"
    deny = ", ".join(config.universe.denylist) if config.universe.denylist else "none"

    return f"""\
CURRENT TIME: {now}

PORTFOLIO
  Book equity available to you: {book_equity:.2f} {config.base_currency}
  Cash: {account.cash:.2f} | Open positions: {len(positions)} / {config.risk.max_open_positions}
  Free position slots: {slots}

OPEN POSITIONS
{_positions_block(positions, managed)}

MANDATE
  Tradable: {', '.join(classes) or 'nothing (all classes disabled)'}
  Shorting: {'allowed' if config.risk.allow_short else 'NOT allowed — long or close only'}
  Allowlist: {allow}
  Denylist: {deny}
  Risk per trade: {config.risk.risk_per_trade_pct:.1%} of book equity
  Max single position: {config.risk.max_position_pct:.0%} of book equity
  Ideas below {config.risk.min_confidence:.2f} confidence are discarded automatically.
  Stops are clamped to [{config.risk.min_stop_pct:.1%}, {config.risk.max_stop_pct:.1%}].
  Typical holding horizon: hours to {config.risk.max_holding_hours:.0f}h, after which
  positions are force-closed.
{('  Operator instructions: ' + config.llm.extra_instructions) if config.llm.extra_instructions else ''}

NEWS ({len(items)} items, newest first)
{news_block}

Return your decisions with submit_analysis. Zero ideas is the correct answer unless \
a headline gives you a specific, near-term, tradable edge on a specific instrument.\
"""
