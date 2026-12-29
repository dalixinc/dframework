package com.dframework.dpaint.exported;

import java.lang.reflect.Method;

/**
 * Java runs it before a program it's named to with {@code -javaagent}, and it calls a probe's {@code prepare()}. run.sh and
 * run.bat first run Java to ask its version, without DPaint's jars, so this loads nothing of DPaint's until it's DPaint.
 */
public final class ProbeAgent {

    private ProbeAgent() {
    }

    /** @param arguments the probe's class, a comma, and the picture it should open */
    public static void premain(String arguments) throws ReflectiveOperationException {
        if (System.getProperty("dframework.appdeck") == null) {
            return;
        }
        int comma = arguments.indexOf(',');
        System.setProperty("probe.picture", arguments.substring(comma + 1));
        Method prepare = Class.forName(arguments.substring(0, comma)).getDeclaredMethod("prepare");
        prepare.setAccessible(true);
        prepare.invoke(null);
    }
}
