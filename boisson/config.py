"""Configuration loading and validation.

Config comes from three layers, later ones win:
  1. defaults defined here
  2. a YAML file (config.yaml by default)
  3. environment variables (BOISSON_* for settings, plain names for secrets)
"""

from __future__ import annotations

import os
from pathlib import Path
from typing import Any, Literal

import yaml
from pydantic import BaseModel, Field, field_validator

Mode = Literal["sim", "paper", "live"]


class RiskConfig(BaseModel):
    # Fraction of equity risked between entry and stop on a single trade.
    risk_per_trade_pct: float = Field(0.01, gt=0, le=0.25)
    # Hard cap on the notional of any single position, as a fraction of equity.
    max_position_pct: float = Field(0.20, gt=0, le=1.0)
    # Cap on the sum of all open position notionals, as a fraction of equity.
    max_gross_exposure_pct: float = Field(0.80, gt=0, le=3.0)
    max_open_positions: int = Field(6, ge=1, le=100)
    # Trading halts for the rest of the UTC day past this loss vs. the day's opening equity.
    max_daily_loss_pct: float = Field(0.06, gt=0, le=1.0)
    # Ideas below this confidence are dropped before sizing.
    min_confidence: float = Field(0.62, ge=0, le=1)
    # Fallbacks when the model does not supply its own levels.
    default_stop_pct: float = Field(0.04, gt=0, lt=1)
    default_take_profit_pct: float = Field(0.08, gt=0, lt=5)
    # Bounds applied to model-supplied levels.
    min_stop_pct: float = Field(0.005, gt=0, lt=1)
    max_stop_pct: float = Field(0.25, gt=0, lt=1)
    # Minimum order notional; smaller sizings are skipped rather than sent.
    min_order_notional: float = Field(10.0, gt=0)
    # Don't open another position in the same symbol within this window.
    symbol_cooldown_minutes: int = Field(90, ge=0)
    # Move the stop to break-even once unrealised gain reaches this fraction.
    breakeven_trigger_pct: float = Field(0.03, ge=0, lt=1)
    # Trail the stop by this fraction of the peak once break-even is armed. 0 disables.
    trailing_stop_pct: float = Field(0.0, ge=0, lt=1)
    # Force-close any position older than this. 0 disables.
    max_holding_hours: float = Field(72.0, ge=0)
    allow_short: bool = False

    @field_validator("max_stop_pct")
    @classmethod
    def _stops_ordered(cls, v: float, info: Any) -> float:
        lo = info.data.get("min_stop_pct")
        if lo is not None and v <= lo:
            raise ValueError("max_stop_pct must be greater than min_stop_pct")
        return v


class UniverseConfig(BaseModel):
    trade_equities: bool = True
    trade_crypto: bool = True
    # Empty allowlist means "anything the broker will trade".
    allowlist: list[str] = Field(default_factory=list)
    denylist: list[str] = Field(default_factory=list)
    # Skip equities whose last price is below this (penny-stock guard).
    min_equity_price: float = Field(3.0, ge=0)
    # Only send equity orders when the regular session is open unless this is set.
    equities_extended_hours: bool = False


class NewsConfig(BaseModel):
    rss_feeds: list[str] = Field(default_factory=list)
    use_alpaca_news: bool = True
    # Symbols to pull Benzinga headlines for; empty means the whole wire.
    alpaca_news_symbols: list[str] = Field(default_factory=list)
    # Ignore anything published longer ago than this.
    max_age_minutes: int = Field(180, ge=1)
    # Upper bound on headlines handed to the model in one cycle.
    max_items_per_cycle: int = Field(40, ge=1, le=200)
    # If non-empty, an item must contain one of these substrings to survive prefiltering.
    keywords: list[str] = Field(default_factory=list)
    # Items matching these are dropped before they reach the model.
    blocklist_keywords: list[str] = Field(default_factory=list)
    request_timeout_seconds: float = Field(15.0, gt=0)


class LLMConfig(BaseModel):
    model: str = "claude-opus-5"
    # Thinking and the answer share this budget on current models, so leave headroom.
    max_tokens: int = Field(16000, ge=2048, le=64000)
    # How hard the model works per cycle: low | medium | high | xhigh | max.
    effort: Literal["low", "medium", "high", "xhigh", "max"] = "high"
    # Extra free-text steering appended to the system prompt.
    extra_instructions: str = ""
    # Give up on a cycle's analysis after this long.
    timeout_seconds: float = Field(180.0, gt=0)


class Config(BaseModel):
    mode: Mode = "paper"
    cycle_seconds: int = Field(300, ge=30)
    # Portfolio the agent is allowed to touch. It never sizes against more than this,
    # even if the brokerage account holds more.
    allocation: float = Field(1000.0, gt=0)
    base_currency: str = "USD"
    data_dir: Path = Path("./data")
    log_level: str = "INFO"
    # Even with no news, re-run the model on open positions every N cycles.
    position_review_cycles: int = Field(6, ge=1)
    # Close everything when the daily loss limit trips, instead of only halting entries.
    flatten_on_daily_loss: bool = True

    risk: RiskConfig = Field(default_factory=RiskConfig)
    universe: UniverseConfig = Field(default_factory=UniverseConfig)
    news: NewsConfig = Field(default_factory=NewsConfig)
    llm: LLMConfig = Field(default_factory=LLMConfig)

    # Secrets — never written back to YAML.
    alpaca_api_key: str = ""
    alpaca_secret_key: str = ""
    anthropic_api_key: str = ""

    @property
    def db_path(self) -> Path:
        return self.data_dir / "boisson.db"

    @property
    def halt_file(self) -> Path:
        return self.data_dir / "HALT"

    def require_secrets(self) -> None:
        missing = []
        if not self.anthropic_api_key:
            missing.append("ANTHROPIC_API_KEY")
        if self.mode in ("paper", "live"):
            if not self.alpaca_api_key:
                missing.append("ALPACA_API_KEY")
            if not self.alpaca_secret_key:
                missing.append("ALPACA_SECRET_KEY")
        if missing:
            raise RuntimeError(
                "Missing credentials: " + ", ".join(missing) + ". Set them in .env or the environment."
            )


DEFAULT_RSS_FEEDS = [
    "https://feeds.a.dj.com/rss/RSSMarketsMain.xml",
    "https://www.cnbc.com/id/100003114/device/rss/rss.html",
    "https://finance.yahoo.com/news/rssindex",
    "https://www.federalreserve.gov/feeds/press_all.xml",
    "https://feeds.bbci.co.uk/news/world/rss.xml",
    "https://www.coindesk.com/arc/outboundfeeds/rss/",
    "https://cointelegraph.com/rss",
]

_ENV_MAP: dict[str, tuple[str, ...]] = {
    "BOISSON_MODE": ("mode",),
    "BOISSON_CYCLE_SECONDS": ("cycle_seconds",),
    "BOISSON_ALLOCATION": ("allocation",),
    "BOISSON_DATA_DIR": ("data_dir",),
    "BOISSON_LOG_LEVEL": ("log_level",),
    "BOISSON_RISK_PER_TRADE_PCT": ("risk", "risk_per_trade_pct"),
    "BOISSON_MAX_POSITION_PCT": ("risk", "max_position_pct"),
    "BOISSON_MAX_OPEN_POSITIONS": ("risk", "max_open_positions"),
    "BOISSON_MAX_DAILY_LOSS_PCT": ("risk", "max_daily_loss_pct"),
    "BOISSON_MIN_CONFIDENCE": ("risk", "min_confidence"),
    "BOISSON_ALLOW_SHORT": ("risk", "allow_short"),
    "BOISSON_TRADE_EQUITIES": ("universe", "trade_equities"),
    "BOISSON_TRADE_CRYPTO": ("universe", "trade_crypto"),
    "BOISSON_LLM_MODEL": ("llm", "model"),
    "BOISSON_LLM_EFFORT": ("llm", "effort"),
}

_BOOLS = {"1": True, "true": True, "yes": True, "on": True,
          "0": False, "false": False, "no": False, "off": False}


def _coerce(raw: str) -> Any:
    low = raw.strip().lower()
    if low in _BOOLS:
        return _BOOLS[low]
    return raw


def _set_path(tree: dict[str, Any], path: tuple[str, ...], value: Any) -> None:
    node = tree
    for key in path[:-1]:
        node = node.setdefault(key, {})
        if not isinstance(node, dict):  # pragma: no cover - malformed YAML
            return
    node[path[-1]] = value


def load_config(path: str | Path | None = None) -> Config:
    """Build a Config from YAML plus environment overrides."""
    try:
        from dotenv import load_dotenv

        load_dotenv(override=False)
    except ImportError:  # pragma: no cover - dotenv is a declared dependency
        pass

    raw: dict[str, Any] = {}
    cfg_path = Path(path) if path else Path(os.environ.get("BOISSON_CONFIG", "config.yaml"))
    if cfg_path.exists():
        loaded = yaml.safe_load(cfg_path.read_text(encoding="utf-8")) or {}
        if not isinstance(loaded, dict):
            raise ValueError(f"{cfg_path} must contain a YAML mapping")
        raw = loaded

    for env_key, dotted in _ENV_MAP.items():
        if env_key in os.environ and os.environ[env_key] != "":
            _set_path(raw, dotted, _coerce(os.environ[env_key]))

    raw.setdefault("news", {})
    if not raw["news"].get("rss_feeds"):
        raw["news"]["rss_feeds"] = list(DEFAULT_RSS_FEEDS)

    raw["alpaca_api_key"] = os.environ.get("ALPACA_API_KEY", raw.get("alpaca_api_key", ""))
    raw["alpaca_secret_key"] = os.environ.get("ALPACA_SECRET_KEY", raw.get("alpaca_secret_key", ""))
    raw["anthropic_api_key"] = os.environ.get("ANTHROPIC_API_KEY", raw.get("anthropic_api_key", ""))

    cfg = Config.model_validate(raw)
    cfg.data_dir.mkdir(parents=True, exist_ok=True)
    return cfg
