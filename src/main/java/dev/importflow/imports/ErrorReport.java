package dev.importflow.imports;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.stereotype.Service;
import java.io.IOException;
import java.io.Writer;
import java.util.UUID;

@Service
public class ErrorReport {
    private final ErrorRepository errors;
    public ErrorReport(ErrorRepository errors) { this.errors = errors; }
    /** The caller checks job ownership before setting response headers; every chunk is also owner-scoped. */
    public void write(long owner, UUID job, Writer writer) throws IOException {
        try (var csv = new CSVPrinter(writer, CSVFormat.RFC4180)) {
            csv.printRecord("record_number","sku","error");
            long after = 0;
            while (true) {
                var chunk = errors.chunk(owner,job,after);
                if (chunk.isEmpty()) { break; }
                for (ImportError error : chunk) { csv.printRecord(error.recordNumber(), safeCell(error.sku()), safeCell(error.message())); }
                after = chunk.getLast().recordNumber();
                csv.flush();
            }
        }
    }
    static String safeCell(String value) {
        if (value.isEmpty()) { return value; }
        String leading = value.stripLeading();
        if (value.charAt(0) == '\t' || value.charAt(0) == '\r' || value.charAt(0) == '\n'
                || (!leading.isEmpty() && "=+-@".indexOf(leading.charAt(0)) >= 0)) { return "'" + value; }
        return value;
    }
}
