package com.option.refit.global.error.fileError.exception;

import com.option.refit.global.error.CustomException;
import com.option.refit.global.error.fileError.FileErrorCode;

public class FileInUseException extends CustomException {
    public FileInUseException() {
        super(FileErrorCode.FILE_IN_USE);
    }
}
