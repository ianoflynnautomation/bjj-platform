package com.bjjeire.api.order;

import static org.assertj.core.api.Assertions.assertThat;

import com.bjjeire.api.common.MailMessage;
import com.bjjeire.api.order.ShopPaymentGateway.ShopCheckoutRequest;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.product.SizeId;
import com.bjjeire.api.registration.RegistrationMailSender;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * Order and sign-up mail, and Stripe return URLs, use the configured organisation (#9140). The shared test properties
 * name it "Test Organisation" with sender "Test Desk" and public URL {@link #SITE}, while the Stripe base is a
 * different host.
 */
@Tag("#9140")
class OrganisationBrandingIT extends OrderIntegrationTest {
    @Autowired
    private RegistrationMailSender registrationMail;

    @Test
    void shouldReturnStripeToThePublicUrlAndSignTheOrderMail() {
        setDeliveryFee(0);
        Product harp = product("branded", 1000, stock(SizeId.M, 2));
        ResponseEntity<String> response = postOrder(orderJson("aoife@example.test", 0, line(harp, SizeId.M, 1)));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String orderId = json(response).at("/orderId").asString();
        ShopCheckoutRequest checkout = shopPaymentGateway.checkouts().getFirst();
        assertThat(checkout.successUrl()).startsWith(SITE + "/shop/checkout/complete");
        assertThat(checkout.cancelUrl()).startsWith(SITE + "/shop/basket");
        assertThat(checkout.successUrl() + checkout.cancelUrl()).doesNotContain("old-stripe-base.invalid");

        ResponseEntity<String> paid = postSignedWebhook(paidEvent("evt_branded", order(orderId)));
        assertThat(paid.getStatusCode()).isEqualTo(HttpStatus.OK);
        MailMessage mail = mailer.awaitSent(1).getFirst();
        assertThat(mail.body()).contains("Test Organisation").contains("Test Desk");
    }

    @Test
    void shouldSignSignUpMailWithTheOrganisation() {
        registrationMail.send(new MailMessage("a@example.test", "You are signed up", "Your place is held."));

        MailMessage mail = mailer.awaitSent(1).getFirst();
        assertThat(mail.body())
                .contains("Your place is held.")
                .contains("Test Organisation")
                .contains("Test Desk");
    }
}
