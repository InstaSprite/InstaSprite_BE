package org.olaz.instasprite_be.member.exception;

import org.olaz.instasprite_be.global.error.ErrorCode;
import org.olaz.instasprite_be.global.error.exception.BusinessException;

public class GoogleOnlyNoPasswordException extends BusinessException {
    public GoogleOnlyNoPasswordException() {
        super(ErrorCode.ACCOUNT_GOOGLE_ONLY_NO_PASSWORD);
    }
}
