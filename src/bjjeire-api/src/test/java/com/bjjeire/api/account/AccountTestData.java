package com.bjjeire.api.account;

/** Request bodies for the account routes. */
final class AccountTestData {
    private AccountTestData() {}

    /** Basic details and complete competitor details; {@code academyJson} is a JSON value such as {@code null}. */
    static String profileJson(String firstName, String academyJson, String affiliationJson) {
        return """
            {
              "firstName": "%s",
              "lastName": "Byrne",
              "competitorDetails": {
                "middleName": "Máire",
                "nationality": "IE",
                "dateOfBirth": "1990-04-12",
                "gender": "FEMALE",
                "belt": "BLUE",
                "academy": %s,
                "affiliation": %s,
                "phone": "+353 87 123 4567",
                "address": {
                  "street": "1 Main Street",
                  "postcode": "D01 X2Y3",
                  "city": "Dublin",
                  "region": "Dublin",
                  "country": "IE"
                }
              }
            }
            """.formatted(firstName, academyJson, affiliationJson);
    }

    static String profileJson(String firstName) {
        return profileJson(firstName, "{ \"name\": \"Team X\" }", "\"Alliance\"");
    }

    /** Basic details only: what creating an account asks for (#7003). Valid, but not enough to sign up. */
    static String minimalProfileJson() {
        return """
            { "firstName": "Aoife", "lastName": "Byrne" }
            """;
    }

    /** Competitor details without gender and belt: saved, but the account still cannot sign up. */
    static String partialCompetitorDetailsJson() {
        return """
            { "firstName": "Aoife", "lastName": "Byrne", "competitorDetails": { "dateOfBirth": "1990-04-12" } }
            """;
    }
}
