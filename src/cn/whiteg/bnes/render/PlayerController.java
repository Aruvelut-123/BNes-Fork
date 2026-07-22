package cn.whiteg.bnes.render;

import br.tiagohm.nestalgia.core.ControlDevice;
import br.tiagohm.nestalgia.core.StandardController;

import java.util.EnumSet;

public final class PlayerController {
    private final EnumSet<Button> pressed = EnumSet.noneOf(Button.class);

    public synchronized void resetButtons() { pressed.clear(); }
    public synchronized void releaseButton(Button button) { if (button != null) pressed.remove(button); }
    public synchronized void pressButton(Button button) { if (button != null) pressed.add(button); }
    public synchronized boolean statusButton(Button button) { return button != null && pressed.contains(button); }

    public synchronized void apply(ControlDevice device) {
        if (!(device instanceof StandardController)) return;
        for (Button button : pressed) device.setBit(button.nestalgia);
    }

    public enum Button {
        A(StandardController.Button.A), B(StandardController.Button.B),
        SELECT(StandardController.Button.SELECT), START(StandardController.Button.START),
        UP(StandardController.Button.UP), DOWN(StandardController.Button.DOWN),
        LEFT(StandardController.Button.LEFT), RIGHT(StandardController.Button.RIGHT);

        final StandardController.Button nestalgia;
        Button(StandardController.Button nestalgia) { this.nestalgia = nestalgia; }
    }
}
