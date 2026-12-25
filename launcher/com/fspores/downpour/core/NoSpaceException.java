package com.fspores.downpour.core;

/** Not enough storage to copy the image before extraction. */
public final class NoSpaceException extends java.io.IOException {
    private static final long serialVersionUID = 1L;
    public final long free, needed;

    public NoSpaceException(long free, long needed) {
        super("need " + needed + " bytes, have " + free);
        this.free = free;
        this.needed = needed;
    }
}
