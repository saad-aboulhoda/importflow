#!/usr/bin/env python3
"""Generate deterministic synthetic products with real CSV quoting (standard library only)."""
import argparse
import csv
from pathlib import Path


def nonnegative(value):
    number = int(value)
    if number < 0:
        raise argparse.ArgumentTypeError('must be nonnegative')
    return number


def generate(path, rows, invalid_every=0, distinct_skus=None, bom=False):
    if distinct_skus is not None and distinct_skus < 1:
        raise ValueError('distinct_skus must be positive')
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open('w', encoding='utf-8-sig' if bom else 'utf-8', newline='') as output:
        writer = csv.writer(output, lineterminator='\n')
        writer.writerow(['sku', 'name', 'price', 'stock'])
        for number in range(1, rows + 1):
            sku_number = (number - 1) % distinct_skus + 1 if distinct_skus else number
            name = f'Synthetic product {number}'
            if number % 17 == 0:
                name += ', quoted comma'
            if number % 101 == 0:
                name += '\nquoted newline'
            cents = number * 137 % 1_000_000
            price = '-1.00' if invalid_every and number % invalid_every == 0 else f'{cents // 100}.{cents % 100:02d}'
            writer.writerow([f'SYN-{sku_number:08d}', name, price, number % 1000])
    return path


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('output', type=Path)
    parser.add_argument('--rows', type=nonnegative, default=10000)
    parser.add_argument('--invalid-every', type=nonnegative, default=0, help='reject each Nth logical row; 0 disables')
    parser.add_argument('--distinct-skus', type=int, help='repeat SKUs to exercise last-valid-record-wins updates')
    parser.add_argument('--bom', action='store_true')
    args = parser.parse_args()
    if args.distinct_skus is not None and args.distinct_skus < 1:
        parser.error('--distinct-skus must be positive')
    result = generate(args.output, args.rows, args.invalid_every, args.distinct_skus, args.bom)
    rejected = args.rows // args.invalid_every if args.invalid_every else 0
    print(f'{result}: {args.rows} logical records, {args.rows - rejected} valid, {rejected} invalid; {result.stat().st_size} bytes')
