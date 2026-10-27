package dev.importflow.imports;

import org.apache.commons.csv.*;
import java.io.*;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;

/** Record positions exclude the header; quoted physical newlines do not advance a position. */
public final class CsvInput implements AutoCloseable {
    private final CSVParser parser;
    private final Iterator<CSVRecord> records;
    private long lastRead;
    public CsvInput(Path path) throws IOException {
        var decoder = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        var reader = new PushbackReader(new BufferedReader(new InputStreamReader(Files.newInputStream(path), decoder)), 1);
        CSVParser opened;
        try {
            int first = reader.read();
            if (first != -1 && first != '\uFEFF') { reader.unread(first); }
            opened = CSVFormat.RFC4180.builder().setHeader().setSkipHeaderRecord(true)
                    .setIgnoreEmptyLines(false).setTrim(true).setAllowMissingColumnNames(false)
                    .setDuplicateHeaderMode(DuplicateHeaderMode.DISALLOW).setLenientEof(false).setTrailingData(false)
                    .get().parse(reader);
        } catch (IOException | RuntimeException e) {
            try { reader.close(); } catch (IOException close) { e.addSuppressed(close); }
            throw new ImportFailure("CSV header is malformed or cannot be read as UTF-8; expected sku,name,price,stock", e);
        }
        parser = opened;
        if (!parser.getHeaderNames().containsAll(List.of("sku", "name", "price", "stock"))) {
            parser.close();
            throw new ImportFailure("Missing required CSV headers: sku, name, price, stock");
        }
        records = parser.iterator();
    }
    public CSVRecord next() {
        try {
            if (!records.hasNext()) { return null; }
            CSVRecord record = records.next();
            lastRead = record.getRecordNumber();
            if (!record.isConsistent()) { throw new ImportFailure("Malformed CSV structure at logical record " + lastRead + ": column count differs from the header"); }
            return record;
        } catch (UncheckedIOException | IllegalStateException e) {
            throw new ImportFailure("Malformed CSV structure or unreadable UTF-8 near logical record " + (lastRead + 1), e);
        }
    }
    @Override public void close() throws IOException { parser.close(); }
}
