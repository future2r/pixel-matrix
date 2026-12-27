package name.ulbricht.pixelmatrix.view;

import java.lang.reflect.Proxy;
import java.util.EnumSet;
import java.util.Set;

import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.TransferMode;

/// Sends the events of keyboard and mouse to the controls. Positions are relative to the target.
final class Events {

    private static final Set<EventType<MouseEvent>> WITH_PRESSED_BUTTON =
            Set.of(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_DRAGGED, MouseEvent.DRAG_DETECTED);

    private Events() {
    }

    static void press(final Node target, final KeyCode code) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
    }

    static void pressWithControl(final Node target, final KeyCode code) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, true, false, false));
    }

    static void pressWithControlAndShift(final Node target, final KeyCode code) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, true, true, false, false));
    }

    static void release(final Node target, final KeyCode code) {
        target.fireEvent(new KeyEvent(KeyEvent.KEY_RELEASED, "", "", code, false, false, false, false));
    }

    static void mouse(final Node target, final EventType<MouseEvent> type, final double x, final double y) {
        mouse(target, type, new Point2D(x, y), 1);
    }

    static void doubleClick(final Node target) {
        mouse(target, MouseEvent.MOUSE_CLICKED, Point2D.ZERO, 2);
    }

    private static void mouse(final Node target, final EventType<MouseEvent> type, final Point2D position,
            final int clicks) {
        final var button = type == MouseEvent.MOUSE_MOVED ? MouseButton.NONE : MouseButton.PRIMARY;
        final var primaryDown = WITH_PRESSED_BUTTON.contains(type);
        final var stillSincePress = type != MouseEvent.DRAG_DETECTED;
        final var inScene = target.localToScene(position);
        target.fireEvent(new MouseEvent(type, inScene.getX(), inScene.getY(), position.getX(), position.getY(),
                button, clicks, false, false, false, false, primaryDown, false, false, false, false,
                stillSincePress, null));
    }

    static void scroll(final Node target, final double delta) {
        scroll(target, Point2D.ZERO, new Point2D(0, delta), false);
    }

    static void scrollWithControl(final Node target, final double delta) {
        scroll(target, Point2D.ZERO, new Point2D(0, delta), true);
    }

    static void scroll(final Node target, final Point2D position, final Point2D delta) {
        scroll(target, position, delta, false);
    }

    private static void scroll(final Node target, final Point2D position, final Point2D delta,
            final boolean control) {
        final var inScene = target.localToScene(position);
        target.fireEvent(new ScrollEvent(ScrollEvent.SCROLL, inScene.getX(), inScene.getY(), position.getX(),
                position.getY(), false, control, false, false, false, false,
                delta.getX(), delta.getY(), delta.getX(), delta.getY(),
                ScrollEvent.HorizontalTextScrollUnits.NONE, 0, ScrollEvent.VerticalTextScrollUnits.NONE, 0, 0, null));
    }

    static DragEvent dragPreset(final EventType<DragEvent> type, final Node target)
            throws ReflectiveOperationException {
        return dragPreset(type, target, Point2D.ZERO);
    }

    /// Sends an event of a dragged preset. The headless platform cannot drag, so the dragboard is created here.
    static DragEvent dragPreset(final EventType<DragEvent> type, final Node target, final Point2D inScene)
            throws ReflectiveOperationException {
        final var x = inScene.getX();
        final var y = inScene.getY();
        final var event = new DragEvent(null, target, type, createDragboard(), x, y, x, y,
                TransferMode.COPY, null, null, null);
        target.fireEvent(event);
        return event;
    }

    private static Dragboard createDragboard() throws ReflectiveOperationException {
        final var constructor = Dragboard.class.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        final var peerType = constructor.getParameterTypes()[0];
        final var peer = Proxy.newProxyInstance(peerType.getClassLoader(), new Class<?>[] {peerType},
                (_, method, arguments) -> switch (method.getName()) {
                    case "hasContent" -> arguments[0] == LibraryController.PRESET;
                    case "getTransferModes" -> EnumSet.of(TransferMode.COPY);
                    default -> null;
                });
        return (Dragboard) constructor.newInstance(peer);
    }
}
