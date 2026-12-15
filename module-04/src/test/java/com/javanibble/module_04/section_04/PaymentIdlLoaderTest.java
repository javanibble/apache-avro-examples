package com.javanibble.module_04.section_04;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.javanibble.module_04.section_01.PaymentFactory;
import com.javanibble.payments.initiation.Currency;
import com.javanibble.payments.initiation.PaymentInitiation;
import com.javanibble.payments.initiation.PaymentStatus;
import com.javanibble.payments.initiation.PaymentStatusReport;

import org.apache.avro.JsonProperties;
import org.apache.avro.Schema;
import org.apache.avro.SchemaParseException;
import org.junit.jupiter.api.Test;

/**
 * Module 4.4 – IDL is a shorter way to write schemas.
 * <p>
 * {@code payment-status.avdl} is used twice: compiled into
 * {@code PaymentStatusReport} by the build, and parsed at runtime by
 * {@code PaymentIdlLoader}. The tests check that both give the same schema.
 */
class PaymentIdlLoaderTest {

    @Test
    void runtimeAndBuildTimeGiveTheSameSchema() {
        assertEquals(PaymentStatusReport.getClassSchema(), PaymentIdlLoader.statusReportSchema());
    }

    @Test
    void importedJsonSchemaIsTheSameAsItsGeneratedClass() {
        Schema payment = PaymentIdlLoader.statusReportSchema().getField("payment").schema();

        assertEquals(PaymentInitiation.getClassSchema(), payment);
    }

    @Test
    void fileSeesItsOwnTypesAndTheImportedOnes() {
        Map<String, Schema> named = PaymentIdlLoader.namedSchemas();

        assertEquals(Set.of(
            "com.javanibble.payments.initiation.PaymentStatusReport",
            "com.javanibble.payments.initiation.PaymentStatus",
            "com.javanibble.payments.initiation.PaymentInitiation",
            "com.javanibble.payments.initiation.Creditor",
            "com.javanibble.payments.initiation.Currency",
            "com.javanibble.payments.initiation.Priority"), named.keySet());
    }

    @Test
    void docCommentsBecomeDoc() {
        Schema report = PaymentIdlLoader.statusReportSchema();

        assertEquals("The status a bank reports back for one payment initiation.", report.getDoc());
        assertTrue(report.getField("reasonCode").doc().startsWith("An ISO 20022 reason code"));
    }

    @Test
    void shorthandAndDefaultsBecomeTheUsualJson() {
        Schema report = PaymentIdlLoader.statusReportSchema();

        // string? reasonCode = null;  is  ["null", "string"] with a null default.
        Schema.Field reasonCode = report.getField("reasonCode");
        assertEquals(List.of(Schema.Type.NULL, Schema.Type.STRING),
            reasonCode.schema().getTypes().stream().map(Schema::getType).toList());
        assertEquals(JsonProperties.NULL_VALUE, reasonCode.defaultVal());

        // enum PaymentStatus { ... } = RECEIVED;  is the enum's own default.
        assertEquals("RECEIVED", report.getField("status").schema().getEnumDefault());
        assertEquals(List.of(), report.getField("warnings").defaultVal());
    }

    @Test
    void generatedClassFromIdlWorksLikeAnyOther() {
        PaymentInitiation payment = PaymentFactory.newPayment(
            "INS-1", "NL91ABNA0417164300", "Acme BV", "DE89370400440532013000",
            12_500L, Currency.EUR, LocalDate.of(2026, 12, 15));

        PaymentStatusReport report = PaymentStatusReport.newBuilder()
            .setReportId("RPT-1")
            .setPayment(payment)
            .build();

        assertEquals(PaymentStatus.RECEIVED, report.getStatus());
        assertNull(report.getReasonCode());
        assertEquals(List.of(), report.getWarnings());
        assertSame(payment, report.getPayment());
    }

    @Test
    void idlWithoutImportsCanBeParsedFromText() {
        Schema schema = PaymentIdlLoader.parse("""
            namespace com.javanibble.payments.initiation;
            schema Acknowledgement;

            record Acknowledgement {
              string instructionId;
              boolean duplicate = false;
            }
            """).getMainSchema();

        assertEquals("com.javanibble.payments.initiation.Acknowledgement", schema.getFullName());
        assertEquals(false, schema.getField("duplicate").defaultVal());
    }

    @Test
    void fileWithoutASchemaDeclarationHasNoMainSchema() {
        assertNull(PaymentIdlLoader.parse("""
            namespace com.javanibble.payments.initiation;
            record Acknowledgement { string instructionId; }
            """).getMainSchema());
    }

    @Test
    void syntaxErrorReportsTheLineAndColumn() {
        SchemaParseException e = assertThrows(SchemaParseException.class, () -> PaymentIdlLoader.parse("""
            namespace com.javanibble.payments.initiation;
            record Acknowledgement { string instructionId }
            """));

        assertTrue(e.getMessage().startsWith("line 2:46 mismatched input '}'"), e.getMessage());
    }

    @Test
    void importsNeedToKnowWhereTheFileIs() throws IOException {
        try (InputStream in = getClass().getResourceAsStream(PaymentIdlLoader.STATUS_REPORT_IDL)) {
            String idl = new String(in.readAllBytes(), StandardCharsets.UTF_8);

            // From bare text there is no directory to resolve "payment-initiation.avsc" against.
            assertThrows(SchemaParseException.class, () -> PaymentIdlLoader.parse(idl));
        }
    }
}
