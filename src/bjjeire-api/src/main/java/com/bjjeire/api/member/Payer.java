package com.bjjeire.api.member;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The person who pays for one or more members. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(Payer.ENTITY_NAME)
public class Payer {
    public static final String ENTITY_NAME = "payers";

    @Id
    private String id;

    private String memberId;

    /** The account that joined and pays online; null when staff added the payer. */
    private String athleteId;

    private String name;
    private String email;

    @Builder.Default
    private List<String> memberIds = new ArrayList<>();

    @Builder.Default
    private Map<String, String> processorCustomerRefs = new LinkedHashMap<>();

    /** The saved method charged off-session, its processor id and our method name ({@code card} …). */
    private String defaultPaymentMethodRef;

    private String defaultPaymentMethod;

    @Builder.Default
    private Long version = 0L;
}
