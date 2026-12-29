package net.netherpath.plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.netherpath.plugin.core.Settings;
import net.netherpath.plugin.core.Spine;

/** One sender's draft: points, settings and where their holograms live. */
public final class Session {
   public final String key;
   public final String label;
   public final UUID playerId;
   public final List<Spine.Point> points = new ArrayList<>();
   public Settings settings = Settings.defaults();
   public int curves = 40;
   public String worldName;
   public Spine.Point buildAnchor;

   public Session(String key, String label, UUID playerId, String worldName) {
      this.key = key;
      this.label = label;
      this.playerId = playerId;
      this.worldName = worldName;
   }
}
