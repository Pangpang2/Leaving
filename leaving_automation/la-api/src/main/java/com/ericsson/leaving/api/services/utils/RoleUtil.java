package com.ericsson.leaving.api.services.utils;

import com.ericsson.leaving.api.models.jpa.RegionGroup;

public class RoleUtil {

    public static String baseName(String name, RegionGroup group) {
        if (name == null || group == null) {
            return name;
        }
        String suffix = group.getRoleSuffix();
        if (suffix != null && !suffix.isEmpty() && name.toLowerCase().endsWith(suffix.toLowerCase())) {
            return name.substring(0, name.length() - suffix.length());
        }
        return name;
    }

    public static boolean isAdminFamily(String roleName) {
        if (roleName == null) {
            return false;
        }
        String lower = roleName.toLowerCase();
        return lower.equals("admin") || lower.startsWith("admin_");
    }

    public static String adminRoleName(RegionGroup group) {
        String suffix = (group == null || group.getRoleSuffix() == null) ? "" : group.getRoleSuffix();
        return "admin" + suffix;
    }

    public static String stripModulePrefix(String role) {
        if (role == null) {
            return null;
        }
        String prefix = "retire_";
        if (role.length() > prefix.length() && role.toLowerCase().startsWith(prefix.toLowerCase())) {
            return role.substring(prefix.length());
        }
        return role;
    }

    public static boolean supportsRole(String supportRoles, RegionGroup group, String role) {
        if (supportRoles == null || role == null) {
            return false;
        }
        for (String entry : supportRoles.split(",")) {
            if (baseName(entry.trim(), group).equalsIgnoreCase(role)) {
                return true;
            }
        }
        return false;
    }
}
