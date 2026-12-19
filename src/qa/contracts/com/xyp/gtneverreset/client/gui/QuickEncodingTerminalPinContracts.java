package com.xyp.gtneverreset.client.gui;

import java.io.IOException;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.InvokeInstruction;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.xyp.gtneverreset.common.gui.container.QuickEncodingTerminalContainer;

import appeng.api.config.PinsRows;

public final class QuickEncodingTerminalPinContracts {

    public static void main(String[] args) throws IOException {
        checkNativeRowsReservation();
        checkIncomingPinGroupResolution();
        checkContainerIgnoresNativePinResize();
        checkGuiPinUpdatesAvoidReinit();
        System.out.println("Quick encoding terminal pin contracts passed");
    }

    private static void checkNativeRowsReservation() {
        // 1080p Auto scale gives native GuiPatternTerm baseRows = 3 (pinMaxSize = 2).
        int reserved = QuickEncodingTerminalGui.PinRowPolicy.nativeRowsForPins(3, 2, 2, 2, 2, 4, 4);
        require(reserved == 5, "expected 5 native rows for 2+2 pin groups, got " + reserved);
        require(reserved - 1 >= 4, "pinMaxSize must fit all active crafting and player pin groups");

        int asymmetric = QuickEncodingTerminalGui.PinRowPolicy.nativeRowsForPins(3, 3, 1, 0, 0, 4, 4);
        require(
            asymmetric == 4,
            "expected 4 native rows for 3 visual crafting (2 groups) + 1 player (1 group), got " + asymmetric);

        int beforeSync = QuickEncodingTerminalGui.PinRowPolicy.nativeRowsForPins(3, 0, 0, 2, 1, 4, 4);
        require(beforeSync == 4, "expected 4 native rows when active pins arrive before GuiSync, got " + beforeSync);

        int tallScreen = QuickEncodingTerminalGui.PinRowPolicy.nativeRowsForPins(8, 1, 1, 1, 1, 4, 4);
        require(tallScreen == 8, "tall screens must keep their larger base row count, got " + tallScreen);

        int clamped = QuickEncodingTerminalGui.PinRowPolicy.nativeRowsForPins(3, 9, 9, 4, 4, 1, 2);
        require(clamped == 4, "pin reservation must respect AE2 max pin row config, got " + clamped);
    }

    private static void checkIncomingPinGroupResolution() {
        require(
            QuickEncodingTerminalGui.PinRowPolicy.incomingNativePinGroups(PinsRows.DISABLED, 2, 4) == 2,
            "stale shrink packet must not drop below synced visual crafting rows");
        require(
            QuickEncodingTerminalGui.PinRowPolicy.incomingNativePinGroups(PinsRows.TWO, 0, 4) == 2,
            "initial packet before GuiSync should apply incoming rows");
        require(
            QuickEncodingTerminalGui.PinRowPolicy.incomingNativePinGroups(PinsRows.DISABLED, 0, 4) == 0,
            "clearing synced rows must allow dropping to zero");
        require(
            QuickEncodingTerminalGui.PinRowPolicy.incomingNativePinGroups(null, 1, 4) == 1,
            "null incoming rows must fall back to synced rows");
        require(
            QuickEncodingTerminalGui.PinRowPolicy.incomingNativePinGroups(PinsRows.FOUR, 6, 2) == 2,
            "incoming rows must respect AE2 max group limit");
    }

    private static void checkContainerIgnoresNativePinResize() throws IOException {
        Map<String, Set<String>> calls = methodCalls(QuickEncodingTerminalContainer.class);
        String setPinsRowsKey = "setPinsRows(Lappeng/api/config/PinsRows;Lappeng/api/config/PinsRows;)V";
        require(calls.containsKey(setPinsRowsKey), "QuickEncodingTerminalContainer must override setPinsRows");
        require(
            calls.get(setPinsRowsKey)
                .isEmpty(),
            "QuickEncodingTerminalContainer#setPinsRows must ignore native PacketPinsUpdate resize requests, found "
                + calls.get(setPinsRowsKey));

        String superCall = "appeng/container/implementations/ContainerPatternTerm#setPinsRows"
            + "(Lappeng/api/config/PinsRows;Lappeng/api/config/PinsRows;)V";
        String monitorableCall = "appeng/container/implementations/ContainerMEMonitorable#setPinsRows"
            + "(Lappeng/api/config/PinsRows;Lappeng/api/config/PinsRows;)V";
        Set<String> applyCalls = calls.get("applyPinRows(I)V");
        require(
            applyCalls != null && (applyCalls.contains(superCall) || applyCalls.contains(monitorableCall)),
            "applyPinRows must still delegate to super.setPinsRows");
        Set<String> restoreCalls = calls.get("restoreNativePinRows()V");
        require(
            restoreCalls != null && (restoreCalls.contains(superCall) || restoreCalls.contains(monitorableCall)),
            "restoreNativePinRows must still delegate to super.setPinsRows");
    }

    private static void checkGuiPinUpdatesAvoidReinit() throws IOException {
        Map<String, Set<String>> calls = methodCalls(QuickEncodingTerminalGui.class);
        require(calls.containsKey("calculateRowsCount()I"), "QuickEncodingTerminalGui must override calculateRowsCount");
        require(calls.containsKey("reinitalize()V"), "QuickEncodingTerminalGui must override reinitalize");
        require(
            calls.containsKey("setPinsRows(Lappeng/api/config/PinsRows;Lappeng/api/config/PinsRows;)V"),
            "QuickEncodingTerminalGui must override setPinsRows");

        for (String method : new String[] { "setPinsRows(Lappeng/api/config/PinsRows;Lappeng/api/config/PinsRows;)V",
            "synchronizeNativePinRows()V",
            "applyNativePinRows(Lappeng/api/config/PinsRows;Lappeng/api/config/PinsRows;)V" }) {
            Set<String> targets = calls.get(method);
            require(targets != null, "Missing expected method " + method);
            for (String target : targets) {
                require(
                    !target.contains("#reinitalize(") && !target.contains("#initGui(")
                        && !target.contains("#setWorldAndResolution("),
                    method + " must update pin slots in place without reinitializing the GUI: " + target);
            }
        }
    }

    private static Map<String, Set<String>> methodCalls(Class<?> type) throws IOException {
        String resource = type.getName()
            .replace('.', '/') + ".class";
        Map<String, Set<String>> calls = new HashMap<>();
        try (InputStream stream = type.getClassLoader()
            .getResourceAsStream(resource)) {
            require(stream != null, "Could not locate class resource " + resource);
            ClassModel model = ClassFile.of()
                .parse(stream.readAllBytes());
            for (MethodModel method : model.methods()) {
                Set<String> targets = new HashSet<>();
                method.code()
                    .ifPresent(code -> {
                        for (CodeElement element : code) {
                            if (element instanceof InvokeInstruction invoke) {
                                targets.add(
                                    invoke.owner()
                                        .asInternalName() + "#"
                                        + invoke.name()
                                            .stringValue()
                                        + invoke.type()
                                            .stringValue());
                            }
                        }
                    });
                calls.put(
                    method.methodName()
                        .stringValue()
                        + method.methodType()
                            .stringValue(),
                    targets);
            }
        }
        return calls;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
