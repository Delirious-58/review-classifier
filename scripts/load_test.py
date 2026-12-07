#!/usr/bin/env python3
"""Proposed load profile. Run against your own local service after mvn verify."""
import argparse
import concurrent.futures
import json
import math
import time
import urllib.error
import urllib.request
import uuid


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--url', default='http://127.0.0.1:8080/api/v1/reviews/classify')
    parser.add_argument('--rate', type=int, default=10)
    parser.add_argument('--seconds', type=int, default=60)
    parser.add_argument('--warmup', type=int, default=10)
    args = parser.parse_args()
    if args.rate <= 0 or args.seconds <= 0 or args.warmup < 0:
        parser.error('rate and seconds must be positive, warmup must be nonnegative')

    prefix = uuid.uuid4().hex

    def invoke(index):
        payload = json.dumps({'reviewId': f'{prefix}-{index}', 'text': 'Отличный товар', 'rating': 5}).encode()
        request = urllib.request.Request(args.url, data=payload, headers={'Content-Type': 'application/json'})
        started = time.monotonic()
        try:
            with urllib.request.urlopen(request, timeout=10) as response:
                result = json.load(response)
                status = response.status
                valid = (result.get('reviewId') == f'{prefix}-{index}' and result.get('sentiment') == 'positive'
                         and result.get('critical') is False and result.get('routingStatus') == 'not_required')
        except urllib.error.HTTPError as error:
            status, valid = error.code, False
        except (OSError, ValueError, TimeoutError):
            status, valid = 0, False
        return (time.monotonic() - started) * 1000, status, valid

    for i in range(-args.warmup, 0):
        _, status, valid = invoke(i)
        if status != 200 or not valid:
            print('Warmup failed: start the configured demonstration service first.')
            return 1

    count = args.rate * args.seconds
    scheduled = time.monotonic()
    futures = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=20) as pool:
        for i in range(count):
            target = scheduled + i / args.rate
            delay = target - time.monotonic()
            if delay > 0:
                time.sleep(delay)
            futures.append(pool.submit(invoke, i))
        results = [f.result() for f in futures]
    elapsed = time.monotonic() - scheduled
    latencies = sorted(r[0] for r in results)
    p95 = latencies[math.ceil(0.95 * len(latencies)) - 1]
    failures = sum(status != 200 or not valid for _, status, valid in results)
    server_errors = sum(500 <= status < 600 for _, status, _ in results)
    passed = failures == 0 and p95 <= 500
    print(json.dumps({'requests': count, 'target_rate_per_second': args.rate, 'elapsed_seconds': round(elapsed, 2),
                      'p95_ms': round(p95, 2), 'failures': failures, 'http_5xx': server_errors,
                      'passed': passed}, ensure_ascii=False, indent=2))
    return 0 if passed else 1


if __name__ == '__main__':
    raise SystemExit(main())
