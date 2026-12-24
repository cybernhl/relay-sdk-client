import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from relay_sdk_client.sdk import RelayClientSdk  # noqa
from relay_sdk_client.client import Client  # noqa
print("ok")
