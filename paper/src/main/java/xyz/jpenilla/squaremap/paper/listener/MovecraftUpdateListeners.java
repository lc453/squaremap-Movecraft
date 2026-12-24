package xyz.jpenilla.squaremap.paper.listener;

import com.google.inject.Inject;
import net.countercraft.movecraft.events.CraftRotateEvent;
import net.countercraft.movecraft.events.CraftTranslateEvent;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.block.BlockState;
import org.bukkit.World;
import org.checkerframework.checker.nullness.qual.NonNull;
import xyz.jpenilla.squaremap.common.coordinate.ChunkCoordinate;
import xyz.jpenilla.squaremap.common.coordinate.CoordinateConversions;
import xyz.jpenilla.squaremap.paper.config.PaperAdvanced;
import xyz.jpenilla.squaremap.paper.world.PaperWorldManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import java.util.HashSet;
import java.util.Set;
import net.countercraft.movecraft.util.hitboxes.HitBox;
import net.countercraft.movecraft.MovecraftLocation;

public final class MovecraftUpdateListeners implements Listener {
    private final JavaPlugin plugin;
    private final PaperWorldManager worldManager;

    public MovecraftUpdateListeners(
        final @NonNull JavaPlugin plugin,
        final @NonNull PaperWorldManager worldManager
    ) {
        this.plugin = plugin;
        this.worldManager = worldManager;
    }

    public void register() {
        // Since this class implements Listener, we must register the class itself
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    public void unregister() {
        // Standard way to unregister all events handled by this class
        HandlerList.unregisterAll(this);
    }

    // --- Replicated Logic from MapUpdateListeners ---

    private void markChunk(final @NonNull Location loc) {
        this.markChunk(loc, false);
    }

    private void markChunk(final @NonNull Location loc, final boolean skipVisibilityCheck) {
        this.worldManager.getWorldIfEnabled(loc.getWorld()).ifPresent(mapWorld -> {
            if (skipVisibilityCheck || locationVisible(loc)) {
                mapWorld.chunkModified(
                    new ChunkCoordinate(
                        CoordinateConversions.blockToChunk(loc.getBlockX()),
                        CoordinateConversions.blockToChunk(loc.getBlockZ())
                    )
                );
            }
        });
    }

    private static boolean locationVisible(final @NonNull Location loc) {
        if (loc.getWorld().hasCeiling()) {
            return true;
        }
        return loc.getY() >= loc.getWorld().getHighestBlockYAt(loc) - 10;
    }

    // --- Movecraft Event Handlers ---

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCraftRotate(final @NonNull CraftRotateEvent event) {
        if (event.getCraft().getWorld() == null) {
            return;
        }
        this.updateHitbox(event.getCraft().getWorld(), event.getOldHitBox(), event.getNewHitBox());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCraftTranslate(final @NonNull CraftTranslateEvent event) {
        if (event.getCraft().getWorld() == null) {
            return;
        }
        if (event.getCraft().getWorld() == event.getWorld()) {
            this.updateHitbox(event.getCraft().getWorld(), event.getOldHitBox(), event.getNewHitBox());
        }
        else {
            // If the craft has moved to a different world, we need to update both worlds
            this.updateHitbox(event.getCraft().getWorld(), event.getOldHitBox(), null);
            this.updateHitbox(event.getWorld(), event.getNewHitBox(), null);
        }
    }

    private void updateHitbox(final @NonNull World world, final @NonNull HitBox hitbox1, HitBox hitbox2) {
        if (hitbox2 == null) {
            hitbox2 = hitbox1;
        }
        // Find the combined bounding box
        int minX = Math.min(hitbox1.getMinX(), hitbox2.getMinX());
        int maxX = Math.max(hitbox1.getMaxX(), hitbox2.getMaxX());
        int minZ = Math.min(hitbox1.getMinZ(), hitbox2.getMinZ());
        int maxZ = Math.max(hitbox1.getMaxZ(), hitbox2.getMaxZ());

        // Convert the combined bounds to chunk coordinates
        int minChunkX = CoordinateConversions.blockToChunk(minX);
        int maxChunkX = CoordinateConversions.blockToChunk(maxX);
        int minChunkZ = CoordinateConversions.blockToChunk(minZ);
        int maxChunkZ = CoordinateConversions.blockToChunk(maxZ);

        // Iterate through the combined range once
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                final int currentX = x;
                final int currentZ = z;
                this.worldManager.getWorldIfEnabled(world).ifPresent(mapWorld -> {
                    mapWorld.chunkModified(new ChunkCoordinate(currentX, currentZ));
                });
            }
        }
    }
}