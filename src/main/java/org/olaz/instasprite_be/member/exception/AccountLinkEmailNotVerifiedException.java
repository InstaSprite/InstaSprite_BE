package org.olaz.instasprite_be.member.exception;

import org.olaz.instasprite_be.global.error.ErrorCode;
import org.olaz.instasprite_be.global.error.exception.BusinessException;

public class AccountLinkEmailNotVerifiedException extends BusinessException {
    public AccountLinkEmailNotVerifiedException() {
        super(ErrorCode.ACCOUNT_LINK_EMAIL_NOT_VERIFIED);
    }
}
