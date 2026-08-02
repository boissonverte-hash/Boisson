from .base import Broker, BrokerError
from .sim import SimBroker, SyntheticPrices

__all__ = ["Broker", "BrokerError", "SimBroker", "SyntheticPrices", "build_broker"]


def build_broker(config):
    """Instantiate the broker matching config.mode."""
    if config.mode == "sim":
        return SimBroker(
            starting_cash=config.allocation,
            state_file=config.data_dir / "sim_broker.json",
        )
    from .alpaca_broker import AlpacaBroker

    return AlpacaBroker(
        api_key=config.alpaca_api_key,
        secret_key=config.alpaca_secret_key,
        paper=(config.mode == "paper"),
    )
