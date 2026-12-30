package com.mytime.common;

/** message는 사용자에게 그대로 보여준다. */
public class InvalidTimeRangeException extends IllegalArgumentException {

    public InvalidTimeRangeException(String message) {
        super(message);
    }
}
