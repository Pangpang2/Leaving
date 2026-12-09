package com.ericsson.leaving.api.config;

import java.util.Set;
import java.util.TreeSet;

public class BotAccounts {
    private static final Set<String> BOT_ACCOUNTS = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    static {
        BOT_ACCOUNTS.add("MVMBOT");
        BOT_ACCOUNTS.add("NOTICEBOT");
        BOT_ACCOUNTS.add("RETIREBOT");
    }

    public static boolean isBot(String cropId) {
        return BOT_ACCOUNTS.contains(cropId.toUpperCase());
    }
}
