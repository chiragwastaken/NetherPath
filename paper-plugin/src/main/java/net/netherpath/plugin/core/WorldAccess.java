package net.netherpath.plugin.core;

/** What the planner needs from a world. */
public interface WorldAccess {
   Block get(int x, int y, int z);

   int minY();

   int maxY();
}
