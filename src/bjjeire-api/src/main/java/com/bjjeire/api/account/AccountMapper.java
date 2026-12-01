package com.bjjeire.api.account;

/** Maps the account document to the holder's view of it. */
final class AccountMapper {
    private AccountMapper() {}

    static AccountDto toDto(Account account) {
        CompetitorDetails details = account.getCompetitorDetails();
        return new AccountDto(
                account.getEmail(),
                account.getEmail() != null,
                account.getFirstName(),
                account.getLastName(),
                details == null
                        ? null
                        : new CompetitorDetailsDto(
                                details.middleName(),
                                details.nationality(),
                                details.dateOfBirth(),
                                details.gender(),
                                details.belt(),
                                details.academy(),
                                details.affiliation(),
                                details.phone(),
                                details.address()),
                account.isProfileComplete(),
                true);
    }
}
