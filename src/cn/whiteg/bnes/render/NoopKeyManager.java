package cn.whiteg.bnes.render;

import br.tiagohm.nestalgia.core.Key;
import br.tiagohm.nestalgia.core.KeyManager;

public final class NoopKeyManager implements KeyManager {
    @Override public boolean isKeyPressed(Key key) { return false; }
    @Override public void refreshKeyState() { }
    @Override public int getMouseX() { return 0; }
    @Override public int getMouseY() { return 0; }
    @Override public int getMouseDx() { return 0; }
    @Override public int getMouseDy() { return 0; }
}
