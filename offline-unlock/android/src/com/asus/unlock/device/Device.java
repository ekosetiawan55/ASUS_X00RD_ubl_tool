package com.asus.unlock.device;

/**
 * JNI bridge class with the same fully-qualified name and native
 * method signatures as the original com.asus.unlock.device.Device,
 * because libunlock.so registers its natives on that exact class
 * (RegisterNatives in JNI_OnLoad).
 *
 * Loading libunlock.so and calling writeNativeSign() here exercises
 * exactly the on-device verification path of the original tool.
 */
public final class Device {

    private static native String getNativeKey();

    private static native String getNativeID();

    private static native String getNativeReason();

    private static native boolean isNativePadMode();

    private static native void writeNativeSign(byte[] sign, int len);

    private Device() {
    }

    public static String nativeKey() {
        return getNativeKey();
    }

    public static String nativeID() {
        return getNativeID();
    }

    public static String nativeReason() {
        return getNativeReason();
    }

    public static boolean nativePadMode() {
        return isNativePadMode();
    }

    public static void writeSign(byte[] sign) {
        writeNativeSign(sign, sign.length);
    }
}
