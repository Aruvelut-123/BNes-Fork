package cn.whiteg.bnes;

import cn.whiteg.bnes.utils.SchedulerUtil;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.List;

public final class MenuManager implements Listener {
    private final BNes plugin;

    public MenuManager(BNes plugin) { this.plugin = plugin; }

    public boolean openCartridges(Player player, int oneBasedPage) {
        int size = plugin.setting.menuRows * 9;
        int pages = Math.max(1, (int) Math.ceil(plugin.getCardFactory().getCardNumber() / (double) size));
        if (oneBasedPage < 1 || oneBasedPage > pages) {
            player.sendMessage(plugin.lang.message("menu.invalid-page"));
            return false;
        }
        List<ItemStack> cards = plugin.getCardFactory().getCardItems(oneBasedPage - 1, size);
        if (cards.isEmpty()) {
            player.sendMessage(plugin.lang.message("menu.empty"));
            return false;
        }
        Holder holder = new Holder(Type.CARTRIDGES, oneBasedPage);
        Inventory inventory = Bukkit.createInventory(holder, size,
                plugin.lang.text("menu.cartridges-title", "page", oneBasedPage, "pages", pages));
        holder.inventory = inventory;
        inventory.setContents(cards.toArray(ItemStack[]::new));
        player.openInventory(inventory);
        return true;
    }

    public boolean openSaves(Player player) {
        return openSaves(player, 1);
    }

    public boolean openSaves(Player player, int oneBasedPage) {
        if (!plugin.setting.savesEnabled) {
            player.sendMessage(plugin.lang.message("commands.saves.disabled"));
            return false;
        }
        List<SaveManager.SaveEntry> entries = plugin.getSaveManager().list(player);
        if (entries.isEmpty()) {
            player.sendMessage(plugin.lang.message("menu.empty"));
            return false;
        }
        int size = plugin.setting.menuRows * 9;
        int pages = Math.max(1, (int) Math.ceil(entries.size() / (double) size));
        if (oneBasedPage < 1 || oneBasedPage > pages) {
            player.sendMessage(plugin.lang.message("menu.invalid-page"));
            return false;
        }
        Holder holder = new Holder(Type.SAVES, oneBasedPage);
        Inventory inventory = Bukkit.createInventory(holder, size,
                plugin.lang.text("menu.saves-title", "page", oneBasedPage, "pages", pages));
        holder.inventory = inventory;
        int from = (oneBasedPage - 1) * size;
        for (int i = 0; i < Math.min(size, entries.size() - from); i++) {
            inventory.setItem(i, plugin.getSaveManager().menuItem(player, entries.get(from + i)));
        }
        player.openInventory(inventory);
        return true;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Holder holder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != event.getView().getTopInventory()) return;
        ItemStack item = event.getCurrentItem();
        if (item == null || item.getType().isAir()) return;
        if (holder.type == Type.CARTRIDGES) purchase(player, item);
        else manageSave(player, item, event.isRightClick(), holder.page);
    }

    private void purchase(Player player, ItemStack item) {
        if (!plugin.getCardFactory().isCard(item)) return;
        double price = plugin.setting.cartridgePrice;
        if (price > 0) {
            if (plugin.getEconomy() == null) {
                player.sendMessage(plugin.lang.message("payment.unavailable"));
                return;
            }
            EconomyResponse response = plugin.getEconomy().withdrawPlayer(player, price);
            if (!response.transactionSuccess()) {
                player.sendMessage(plugin.lang.message("payment.insufficient", "price", price, "error", response.errorMessage));
                return;
            }
            player.sendMessage(plugin.lang.message("payment.charged", "price", price, "name", item.getItemMeta().getDisplayName()));
        }
        plugin.getPlayerNms().addInvOrDrop(player.getInventory(), item.clone());
        player.closeInventory();
        plugin.getLogger().info("[Cartridge] " + player.getName() + " received " + item.getItemMeta().getDisplayName() + " price=" + price);
    }

    private void manageSave(Player player, ItemStack item, boolean delete, int page) {
        if (delete) {
            if (plugin.getSaveManager().delete(player, item)) player.sendMessage(plugin.lang.message("save.deleted"));
            player.closeInventory();
            SchedulerUtil.run(player, plugin, () -> {
                int size = plugin.setting.menuRows * 9;
                int pages = Math.max(1, (int) Math.ceil(plugin.getSaveManager().list(player).size() / (double) size));
                openSaves(player, Math.min(page, pages));
            });
        } else {
            ItemStack downloaded = plugin.getSaveManager().downloadItem(player, item);
            if (downloaded != null) {
                plugin.getPlayerNms().addInvOrDrop(player.getInventory(), downloaded);
                player.sendMessage(plugin.lang.message("save.item-received"));
                player.closeInventory();
            }
        }
    }

    private enum Type { CARTRIDGES, SAVES }
    private static final class Holder implements InventoryHolder {
        private final Type type;
        private final int page;
        private Inventory inventory;
        private Holder(Type type, int page) { this.type = type; this.page = page; }
        @Override public Inventory getInventory() { return inventory; }
    }
}
