package net.netherpath.plugin;

import net.netherpath.plugin.core.Style;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class NetherPathPlugin extends JavaPlugin {
   public SessionManager sessions;
   public BuildManager buildManager;
   public HologramManager holograms;
   private NamespacedKey wandKey;

   @Override
   public void onEnable() {
      this.saveDefaultConfig();
      this.wandKey = new NamespacedKey(this, "wand");
      this.sessions = new SessionManager();
      this.buildManager = new BuildManager(this);
      this.holograms = new HologramManager(this, this.sessions);
      this.getServer().getPluginManager().registerEvents(new WandListener(this), this);
      this.getServer().getPluginManager().registerEvents(new MenuListener(), this);
      PathCommand executor = new PathCommand(this);
      PluginCommand command = this.getCommand("netherpath");
      if (command != null) {
         command.setExecutor(executor);
         command.setTabCompleter(executor);
      }
      this.holograms.start();
      this.getLogger().info("NetherPath enabled with " + Style.ALL.size() + " styles.");
   }

   @Override
   public void onDisable() {
      if (this.holograms != null) {
         this.holograms.stop();
      }
      if (this.buildManager != null) {
         this.buildManager.shutdown();
      }
   }

   public NamespacedKey wandKey() {
      return this.wandKey;
   }
}
