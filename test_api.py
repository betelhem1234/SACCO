import urllib.request
import json
req = urllib.request.Request('http://localhost:8080/sacco/api/approval-limits/transaction-types')
try:
    with urllib.request.urlopen(req) as response:
        print(json.dumps(json.loads(response.read()), indent=2))
except Exception as e:
    print(e)
