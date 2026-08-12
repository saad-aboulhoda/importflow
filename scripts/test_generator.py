"""Run with: python -m unittest discover -s scripts -p 'test_*.py'."""
import csv
from pathlib import Path
import tempfile
import unittest
from generate_csv import generate


class GeneratorTest(unittest.TestCase):
    def test_logical_counts_bom_quotes_invalid_rows_and_duplicates(self):
        with tempfile.TemporaryDirectory() as directory:
            path = generate(Path(directory) / 'products.csv', 202, invalid_every=10, distinct_skus=50, bom=True)
            self.assertTrue(path.read_bytes().startswith(b'\xef\xbb\xbf'))
            with path.open(encoding='utf-8-sig', newline='') as source:
                rows = list(csv.DictReader(source))
            self.assertEqual(len(rows), 202)
            self.assertEqual(sum(row['price'] == '-1.00' for row in rows), 20)
            self.assertEqual(len({row['sku'] for row in rows}), 50)
            self.assertTrue(any(',' in row['name'] for row in rows))
            self.assertTrue(any('\n' in row['name'] for row in rows))

    def test_zero_rows_produces_a_valid_header(self):
        with tempfile.TemporaryDirectory() as directory:
            path = generate(Path(directory) / 'empty.csv', 0)
            with path.open(newline='') as source:
                self.assertEqual(list(csv.reader(source)), [['sku', 'name', 'price', 'stock']])


if __name__ == '__main__':
    unittest.main()
