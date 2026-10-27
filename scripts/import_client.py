#!/usr/bin/env python3
"""Session/CSRF-aware ImportFlow client using only the Python standard library."""
import argparse
from datetime import datetime
import getpass
from html.parser import HTMLParser
import http.client
import http.cookiejar
import json
import os
from pathlib import Path
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid


class CsrfInput(HTMLParser):
    token = None
    def handle_starttag(self, tag, attrs):
        values = dict(attrs)
        if tag == 'input' and values.get('name') == '_csrf':
            self.token = values.get('value')


class Session:
    def __init__(self, base_url='http://localhost:8080'):
        self.base_url = base_url.rstrip('/')
        self.cookies = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.cookies))

    def request(self, path, data=None, headers=None):
        request = urllib.request.Request(self.base_url + path, data=data, headers=headers or {})
        try:
            with self.opener.open(request, timeout=60) as response:
                return response.read(), response.geturl()
        except urllib.error.HTTPError as error:
            raise RuntimeError(f'HTTP {error.code}: {error.read(1000).decode("utf-8", errors="replace")}') from error

    def token(self, path='/imports'):
        body, _ = self.request(path)
        parser = CsrfInput()
        parser.feed(body.decode('utf-8'))
        if not parser.token:
            raise RuntimeError('No CSRF form token returned; verify the URL and signed-in session')
        return parser.token

    def login(self, username, password):
        data = urllib.parse.urlencode({'username': username, 'password': password, '_csrf': self.token('/login')}).encode()
        _, location = self.request('/login', data, {'Content-Type': 'application/x-www-form-urlencoded'})
        if '/login' in urllib.parse.urlsplit(location).path:
            raise RuntimeError('Login failed; check credentials and the dev profile')
        self.get_json('/api/imports?size=1')

    def get_json(self, path):
        body, _ = self.request(path, headers={'Accept': 'application/json'})
        return json.loads(body)

    def upload(self, file):
        file = Path(file)
        csrf = self.token()
        target = urllib.parse.urlsplit(self.base_url)
        boundary = 'ImportFlow' + uuid.uuid4().hex
        filename = file.name.replace('"', '_').replace('\r', '_').replace('\n', '_').encode('ascii', errors='replace').decode()
        prefix = (f'--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{filename}"\r\nContent-Type: text/csv\r\n\r\n').encode()
        suffix = f'\r\n--{boundary}--\r\n'.encode()
        cookie_request = urllib.request.Request(self.base_url + '/api/imports')
        self.cookies.add_cookie_header(cookie_request)
        connection_class = http.client.HTTPSConnection if target.scheme == 'https' else http.client.HTTPConnection
        connection = connection_class(target.hostname, target.port, timeout=120)
        try:
            connection.putrequest('POST', target.path.rstrip('/') + '/api/imports')
            connection.putheader('Content-Type', 'multipart/form-data; boundary=' + boundary)
            connection.putheader('Content-Length', str(len(prefix) + file.stat().st_size + len(suffix)))
            connection.putheader('X-CSRF-TOKEN', csrf)
            connection.putheader('Accept', 'application/json')
            cookie = cookie_request.get_header('Cookie')
            if cookie:
                connection.putheader('Cookie', cookie)
            connection.endheaders()
            connection.send(prefix)
            with file.open('rb') as source:
                while chunk := source.read(64 * 1024):
                    connection.send(chunk)
            connection.send(suffix)
            response = connection.getresponse()
            body = response.read().decode('utf-8')
            if response.status != 202:
                raise RuntimeError(f'Upload returned HTTP {response.status}: {body[:1000]}')
            return json.loads(body)
        finally:
            connection.close()

    def retry(self, job):
        body, _ = self.request(f'/api/imports/{job}/retry', b'', {'X-CSRF-TOKEN': self.token(), 'Accept': 'application/json'})
        return json.loads(body)

    def wait(self, job, timeout=300, until_processed=None, progress=True):
        deadline = time.monotonic() + timeout
        last = None
        while time.monotonic() < deadline:
            current = self.get_json(f'/api/imports/{job}')
            state = (current['status'], current['processedCount'], current['attemptCount'])
            if progress and state != last:
                print(json.dumps({key: current[key] for key in ['id', 'status', 'processedCount', 'validCount', 'invalidCount', 'attemptCount']}), flush=True)
                last = state
            if until_processed is not None and current['status'] == 'RUNNING' and current['processedCount'] >= until_processed:
                return current
            if current['status'] in ('COMPLETED', 'FAILED'):
                if until_processed is not None:
                    raise RuntimeError('Import stopped before a running checkpoint could be observed; use a larger dataset for the crash demonstration')
                return current
            time.sleep(.25)
        raise TimeoutError(f'Import did not reach the requested state within {timeout} seconds')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--url', default='http://localhost:8080')
    parser.add_argument('--user', default='alice')
    parser.add_argument('--password', default=os.environ.get('IMPORTFLOW_PASSWORD'), help='prefer IMPORTFLOW_PASSWORD or the interactive prompt')
    commands = parser.add_subparsers(dest='command', required=True)
    upload = commands.add_parser('upload')
    upload.add_argument('file', type=Path)
    upload.add_argument('--wait', action='store_true')
    upload.add_argument('--timeout', type=float, default=600)
    for name in ['status', 'retry', 'wait', 'wait-progress']:
        command = commands.add_parser(name)
        command.add_argument('job', type=uuid.UUID)
        if name in ['wait', 'wait-progress']:
            command.add_argument('--timeout', type=float, default=600)
        if name == 'wait-progress':
            command.add_argument('--records', type=int, default=1000)
    args = parser.parse_args()
    session = Session(args.url)
    session.login(args.user, args.password or getpass.getpass('Password: '))
    if args.command == 'upload':
        started = time.perf_counter()
        created = session.upload(args.file)
        print(json.dumps(created), flush=True)
        if args.wait:
            result = session.wait(created['id'], args.timeout)
            result['clientElapsedSeconds'] = round(time.perf_counter() - started, 3)
            if result['startedAt'] and result['completedAt']:
                result['serverProcessingSeconds'] = (datetime.fromisoformat(result['completedAt']) - datetime.fromisoformat(result['startedAt'])).total_seconds()
            print(json.dumps(result))
            if result['status'] != 'COMPLETED':
                raise SystemExit(2)
    elif args.command == 'status':
        print(json.dumps(session.get_json(f'/api/imports/{args.job}')))
    elif args.command == 'retry':
        print(json.dumps(session.retry(args.job)))
    else:
        result = session.wait(args.job, args.timeout, args.records if args.command == 'wait-progress' else None)
        print(json.dumps(result))
        if result['status'] == 'FAILED':
            raise SystemExit(2)


if __name__ == '__main__':
    try:
        main()
    except (RuntimeError, TimeoutError, OSError) as error:
        raise SystemExit(str(error)) from error
