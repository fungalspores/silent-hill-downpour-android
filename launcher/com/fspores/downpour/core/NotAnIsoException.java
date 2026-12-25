package com.fspores.downpour.core;

/** The imported file is not a raw XDVDFS (GDFX) disc image; {@link #reason} says what it is instead. */
public final class NotAnIsoException extends java.io.IOException {
    private static final long serialVersionUID = 1L;

    public enum Reason {
        /** STFS container (CON / LIVE / PIRS): a Games-on-Demand or Xbox Live Arcade rip. */
        GOD_CONTAINER,
        /** UDF / ISO9660 data disc (rebuilt by ImgBurn & co., or the PS3 version). */
        UDF_DISC,
        /** zip / rar / 7z archive renamed to .iso, or a split part (.iso.001). */
        ARCHIVE,
        /** The file is too short to be a disc image, or the beginning is all zeros (bad/incomplete dump). */
        EMPTY_OR_TRUNCATED,
        /** The user picked a single file from an already extracted game (default.xex etc.). */
        SINGLE_FILE,
        /** Far too small for a disc image (an archive part, a save, a text file...). */
        TOO_SMALL,
        /** "Import folder": no default.xex in the picked folder (nor one level deeper). */
        NO_GAME_IN_FOLDER,
        UNKNOWN
    }

    public final Reason reason;

    public NotAnIsoException(Reason reason, String detail) {
        super(detail);
        this.reason = reason;
    }
}
