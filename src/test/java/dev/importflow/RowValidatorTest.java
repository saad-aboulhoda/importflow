package dev.importflow;

import dev.importflow.imports.ProcessedRecord;
import dev.importflow.imports.RowValidator;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.Arguments;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.stream.Stream;
import static org.assertj.core.api.Assertions.assertThat;

class RowValidatorTest {
    private ProcessedRecord row(String sku, String name, String price, String stock) throws Exception {
        var text = new StringWriter();
        try (var printer = new CSVPrinter(text, CSVFormat.RFC4180)) {
            printer.printRecord("sku","name","price","stock"); printer.printRecord(sku,name,price,stock);
        }
        try (var csv = CSVFormat.RFC4180.builder().setHeader().setSkipHeaderRecord(true).get().parse(new StringReader(text.toString()))) {
            return new RowValidator().validate(csv.iterator().next());
        }
    }
    static Stream<Arguments> invalidValues() {
        return Stream.of(
            Arguments.of(" ","Name","1","1","sku"), Arguments.of("A","\t","1","1","name"),
            Arguments.of("A".repeat(101),"Name","1","1","sku"), Arguments.of("A","N".repeat(256),"1","1","name"),
            Arguments.of("A","Name","1.001","1","price"), Arguments.of("A","Name","-1","1","price"),
            Arguments.of("A","Name","1e2","1","price"), Arguments.of("A","Name","10000000000.00","1","price"),
            Arguments.of("A","Name","NaN","1","price"), Arguments.of("A","Name","1","2147483648","stock"),
            Arguments.of("A","Name","1","-1","stock"), Arguments.of("A","Name","1","1.0","stock"),
            Arguments.of("A\0","Name","1","1","NUL"));
    }
    @ParameterizedTest @MethodSource("invalidValues")
    void invalidFieldsBecomeBoundedRecordErrors(String sku, String name, String price, String stock, String expected) throws Exception {
        var result = row(sku,name,price,stock);
        assertThat(result.valid()).isFalse(); assertThat(result.error()).contains(expected).hasSizeLessThanOrEqualTo(1000);
        assertThat(result.skuExcerpt()).doesNotContain("\0");
    }
    @Test void boundaryValuesAndTrimmingUseExactDecimals() throws Exception {
        var result = row(" A ", " Name ", " 9999999999.99 ", "2147483647");
        assertThat(result.valid()).isTrue(); assertThat(result.product().sku()).isEqualTo("A");
        assertThat(result.product().name()).isEqualTo("Name"); assertThat(result.product().price()).isEqualByComparingTo("9999999999.99");
        assertThat(result.product().stock()).isEqualTo(Integer.MAX_VALUE);
    }
}
