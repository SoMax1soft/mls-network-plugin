// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.player.bukkit;

import italy.mlsac.net.player.PermissionAuthority;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.RegisteredServiceProvider;

public final class InstalledPermissionPlugin implements PermissionAuthority {

    private static final List<String> KNOWN = List.of("LuckPerms", "PermissionsEx", "GroupManager", "UltraPermissions",
            "PowerRanks", "zPermissions", "bPermissions", "PermissionsBukkit");
    private static final String VAULT_PERMISSION = "net.milkbowl.vault.permission.Permission";
    private static final String VAULT_FALLBACK = "SuperPerms";
    static final long RECHECK_NANOS = TimeUnit.SECONDS.toNanos(5);

    private final BooleanSupplier lookup;
    private final LongSupplier nanos;
    private volatile Checked checked;

    public InstalledPermissionPlugin() {
        this(InstalledPermissionPlugin::look, System::nanoTime);
    }

    InstalledPermissionPlugin(BooleanSupplier lookup, LongSupplier nanos) {
        this.lookup = lookup;
        this.nanos = nanos;
    }

    @Override
    public boolean installed() {
        long now = nanos.getAsLong();
        Checked known = checked;
        if (known != null && now - known.at() < RECHECK_NANOS) {
            return known.installed();
        }
        boolean installed = lookup.getAsBoolean();
        checked = new Checked(installed, now);
        return installed;
    }

    private static boolean look() {
        PluginManager plugins = Bukkit.getPluginManager();
        for (String name : KNOWN) {
            Plugin plugin = plugins.getPlugin(name);
            if (plugin != null && plugin.isEnabled()) {
                return true;
            }
        }
        return vaultProvider();
    }

    private static boolean vaultProvider() {
        try {
            Class<?> service = Class.forName(VAULT_PERMISSION);
            RegisteredServiceProvider<?> registration = Bukkit.getServicesManager().getRegistration(service);
            if (registration == null) {
                return false;
            }
            Object provider = registration.getProvider();
            Object name = provider.getClass().getMethod("getName").invoke(provider);
            return name != null && !VAULT_FALLBACK.equalsIgnoreCase(name.toString());
        } catch (ReflectiveOperationException | LinkageError absent) {
            return false;
        }
    }

    private record Checked(boolean installed, long at) {
    }
}
