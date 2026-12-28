package com.custiva.hub.identity.application;

import com.custiva.hub.identity.domain.Account;

public record SignedIn(Account account, boolean isNewAccount, Tokens tokens) {
}
