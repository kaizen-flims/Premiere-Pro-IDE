"""Read the exact public endpoint used by Android, without credentials or account data."""
import json
import re
from pathlib import Path
from urllib.request import Request, urlopen


def constant(path, name):
    return re.search(rf'const val {name} = "([^"]+)"', Path(path).read_text())[1]


api = "cloud/CloudApi.kt"
url = constant(api, "BASE") + constant("cloud/live/LiveConfig.kt", "PATH")
key = constant(api, "KEY")
assert key.startswith("sb_publishable_")
for channel in (1, 2):
    with urlopen(Request(url.format(channel=channel), headers={"apikey": key}), timeout=20) as response:
        row, = json.load(response)
    assert row["id"] == channel
    assert type(row["prefetch_tracks"]) is int and row["prefetch_tracks"] in range(3)
    assert type(row["liquid_glass_allowed"]) is bool and type(row["automatic_quality_search"]) is bool
    assert isinstance(row["announcement"], str) and len(row["announcement"]) <= 320
    assert type(row["encore_enabled"]) is bool
    print(f"Config channel {channel} validated, Encore enabled = {row['encore_enabled']}")
