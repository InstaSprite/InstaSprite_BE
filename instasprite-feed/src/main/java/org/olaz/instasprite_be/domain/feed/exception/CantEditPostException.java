package org.olaz.instasprite_be.domain.feed.exception;

import org.olaz.instasprite_be.global.error.ErrorCode;
import org.olaz.instasprite_be.global.error.exception.BusinessException;

public class CantEditPostException extends BusinessException {
	public CantEditPostException() {
		super(ErrorCode.POST_CANT_EDIT);
	}
}
