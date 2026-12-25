package org.popcraft.bolt.listeners.adapter;

import io.papermc.paper.event.block.JukeboxPlaylistAdvanceEvent;
import org.bukkit.block.Block;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.Inventory;

public record JukeboxPlaylistAdvanceEventListener(Handler handler) implements Listener {
    public static boolean canUse() {
        try {
            Class.forName("io.papermc.paper.event.block.JukeboxPlaylistAdvanceEvent");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    @EventHandler
    public void onJukeboxPlaylistAdvance(final JukeboxPlaylistAdvanceEvent e) {
        handler.accept(e.getBlock(), e.getPlaylistInventory(), e);
    }

    @FunctionalInterface
    public interface Handler {
        void accept(Block jukebox, Inventory playlist, Cancellable event);
    }
}
