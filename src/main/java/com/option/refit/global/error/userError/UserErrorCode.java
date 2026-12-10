package com.option.refit.global.error.userError;

import com.option.refit.global.error.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum UserErrorCode implements ErrorCode {
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 사용자입니다"),
    USER_ACCESS_DENIED(HttpStatus.FORBIDDEN, "본인의 정보만 조회할 수 있습니다"),
    INVALID_FILE_FORMAT(HttpStatus.BAD_REQUEST,"지원하지 않는 이미지 형식입니다");

    private final HttpStatus httpStatus;
    private final String message;
}