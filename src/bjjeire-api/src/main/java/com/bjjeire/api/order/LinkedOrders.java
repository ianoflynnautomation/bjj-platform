package com.bjjeire.api.order;

import com.bjjeire.api.account.AccountOrderOwner;
import org.springframework.data.mongodb.core.query.Criteria;

/**
 * The orders that belong to an account (data-model § "Linked orders"): those it placed signed in (#7007), and guest
 * orders under its verified email (#7012). Both are stored lower-cased and trimmed, so equality ignores case and
 * surrounding spaces and nothing else (#7014). No verified email, no guest orders (#7013). Released orders never
 * (#7024): release removes {@code accountId} and sets {@code releasedAt}. Listing, reading, releasing and the deletion
 * blocker all use this one rule.
 */
final class LinkedOrders {
    private LinkedOrders() {}

    static Criteria linkedTo(AccountOrderOwner owner) {
        Criteria owned = Criteria.where("accountId")
                .is(owner.accountId())
                .and("releasedAt")
                .exists(false);
        if (owner.email() == null) {
            return owned;
        }
        // is(null) matches a field that is absent or null alike.
        Criteria guest = Criteria.where("accountId")
                .is(null)
                .and("releasedAt")
                .is(null)
                .and("email")
                .is(owner.email());
        return new Criteria().orOperator(owned, guest);
    }
}
