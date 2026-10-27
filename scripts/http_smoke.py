#!/usr/bin/env python3
"""Verify the packaged service on a fresh development database; recheck after a restart."""
import argparse
import csv
import io
import json
import os
from pathlib import Path
from import_client import Session


def verify(session, manifest):
    for expected in manifest['completed']:
        actual = session.get_json('/api/imports/' + expected['id'])
        assert actual['status'] == 'COMPLETED', actual
        for key in ('processedCount', 'validCount', 'invalidCount'):
            assert actual[key] == expected[key], actual
    assert session.get_json('/api/products?size=1')['totalElements'] == 2
    body, _ = session.request('/api/imports/' + manifest['completed'][1]['id'] + '/errors.csv')
    rejected = list(csv.DictReader(io.StringIO(body.decode('utf-8'))))
    assert len(rejected) == 3, rejected
    assert {row['record_number'] for row in rejected} == {'2', '3', '4'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--url', default='http://localhost:8080')
    parser.add_argument('--manifest', type=Path, default=Path('.local/http-smoke.json'))
    parser.add_argument('--verify-after-restart', action='store_true')
    args = parser.parse_args()
    session = Session(args.url)
    session.login('alice', os.environ.get('IMPORTFLOW_PASSWORD', 'alice-local-only'))
    if args.verify_after_restart:
        manifest = json.loads(args.manifest.read_text())
        verify(session, manifest)
        # This retry must reopen the same persisted input after container restart.
        # Seeing the original header error also proves the input is still readable.
        session.retry(manifest['failed'])
        failed = session.wait(manifest['failed'], 60, progress=False)
        assert failed['status'] == 'FAILED' and failed['attemptCount'] == 2, failed
        assert 'Missing required CSV headers' in failed['failureSummary'], failed
        print('PASS: completed jobs/products/reports and failed-job input persist across container restart')
        return
    manifest = {'completed': []}
    for file, processed, valid, invalid in [('samples/valid.csv', 2, 2, 0), ('samples/invalid-values.csv', 5, 2, 3)]:
        created = session.upload(file)
        final = session.wait(created['id'], 60, progress=False)
        assert final['status'] == 'COMPLETED', final
        manifest['completed'].append({'id': created['id'], 'processedCount': processed, 'validCount': valid, 'invalidCount': invalid})
    created = session.upload('samples/missing-headers.csv')
    failed = session.wait(created['id'], 60, progress=False)
    assert failed['status'] == 'FAILED' and failed['attemptCount'] == 1, failed
    manifest['failed'] = created['id']
    verify(session, manifest)
    bob = Session(args.url)
    bob.login('bob', os.environ.get('DEV_BOB_PASSWORD', 'bob-local-only'))
    assert bob.get_json('/api/products')['totalElements'] == 0
    assert bob.get_json('/api/imports')['totalElements'] == 0
    try:
        bob.get_json('/api/imports/' + manifest['completed'][0]['id'])
    except RuntimeError as error:
        assert 'HTTP 404' in str(error), error
    else:
        raise AssertionError('A foreign job was accessible')
    args.manifest.parent.mkdir(parents=True, exist_ok=True)
    args.manifest.write_text(json.dumps(manifest, indent=2) + '\n')
    print('PASS: real session/CSRF uploads, committed counters, product upserts, rejection report and owner isolation')


if __name__ == '__main__':
    main()
