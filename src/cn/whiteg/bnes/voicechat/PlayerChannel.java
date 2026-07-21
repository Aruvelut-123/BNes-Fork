package cn.whiteg.bnes.voicechat;

import org.bukkit.entity.Player;
import su.plo.voice.api.server.player.VoiceServerPlayer;

public class PlayerChannel {
    final Player player;
    final VoiceServerPlayer voicePlayer;

    public PlayerChannel(Player player, VoiceServerPlayer voicePlayer) {
        this.player = player;
        this.voicePlayer = voicePlayer;
    }

    public void close() {
    }

    public void sendMessage(byte[] bytes) {
    }

    public void sendMessage(short[] shorts) {
    }

    public boolean isClose() {
        return false;
    }

    public Player getPlayer() {
        return player;
    }
}
