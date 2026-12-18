package com.bjjeire.api.billing;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import tools.jackson.databind.JsonNode;

/**
 * A parent who does not train joins two children: three people, two members with their own records, one charge and one
 * receipt each period, and the parent sees the children they pay for ({@code #9212}).
 */
class BillingFamilyIT extends BillingIntegrationTest {
    private static final String PARENT = "family-parent";

    @Test
    @Tag("#9212")
    void shouldChargeTheParentOnceAndReceiptOnceForTwoChildren() {
        billingOn();
        String planId = monthlyPlan(4500, null);

        ResponseEntity<String> joined = join("""
                {"locationId":"%s","planId":"%s",
                 "payer":{"name":"Pat Murphy","email":"pat@example.test"},
                 "members":[{"name":"Saoirse Murphy","dateOfBirth":"2016-04-02","self":false},
                            {"name":"Oisin Murphy","dateOfBirth":"2018-09-14","self":false}],
                 "waiver":{"version":"2026-1","signedBy":"Pat Murphy"}}
                """.formatted(HERE, planId), accountToken(PARENT));

        assertThat(joined.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode result = body(joined);
        String payerId = result.path("payerId").asString();
        List<String> children = ids(result.path("memberIds"));
        assertThat(children).hasSize(2).doesNotHaveDuplicates();
        assertThat(ids(result.path("membershipIds"))).hasSize(2).doesNotHaveDuplicates();
        Payer payer = mongoTemplate.findById(payerId, Payer.class);
        assertThat(payer.getMemberId()).as("the parent does not train").isNull();
        assertThat(payer.getAthleteId()).isEqualTo(PARENT);
        assertThat(payer.getMemberIds()).containsExactlyInAnyOrderElementsOf(children);
        for (String childId : children) {
            Member child = mongoTemplate.findById(childId, Member.class);
            assertThat(child.getAthleteId()).as("children have no sign-in").isNull();
            assertThat(child.getPayerId()).isEqualTo(payerId);
            assertThat(child.getState()).isEqualTo(Member.ACTIVE);
        }

        List<Invoice> invoices = invoicesFor(payerId);
        assertThat(invoices).singleElement().satisfies(invoice -> {
            assertThat(invoice.getLines())
                    .extracting(InvoiceLine::memberId)
                    .containsExactlyInAnyOrderElementsOf(children);
            assertThat(invoice.getTotal()).isEqualTo(9000);
        });

        saveMethod(payerId, "card");
        assertThat(paymentProcessor.charges())
                .singleElement()
                .satisfies(charge -> assertThat(charge.amount()).isEqualTo(9000));
        confirmLastCharge();
        List<MailMessage> receipts = mailer.awaitSent(1);
        assertThat(receipts)
                .filteredOn(mail -> "pat@example.test".equals(mail.to()))
                .hasSize(1);
        assertThat(receipts.getFirst().body()).contains("Saoirse Murphy").contains("Oisin Murphy");

        JsonNode family = body(get(ApiRoutes.ME_FAMILY, accountToken(PARENT)));
        List<String> familyIds = new ArrayList<>();
        family.forEach(row -> familyIds.add(row.path("id").asString()));
        assertThat(familyIds).containsExactlyInAnyOrderElementsOf(children);

        runOn("2026-06-30");

        assertThat(invoicesFor(payerId)).hasSize(2);
        assertThat(invoicesFor(payerId).getLast().getLines()).hasSize(2);
        assertThat(paymentProcessor.charges()).hasSize(2);
        assertThat(paymentProcessor.charges().getLast().amount()).isEqualTo(9000);

        JsonNode mine = body(get(ApiRoutes.ME_BILLING, accountToken(PARENT)));
        assertThat(mine.path("invoices")).hasSize(2);
        assertThat(get(ApiRoutes.ME_BILLING, accountToken("someone-else")).getBody())
                .doesNotContain(payerId);
    }

    private static List<String> ids(JsonNode array) {
        List<String> ids = new ArrayList<>();
        array.forEach(node -> ids.add(node.asString()));
        return ids;
    }
}
