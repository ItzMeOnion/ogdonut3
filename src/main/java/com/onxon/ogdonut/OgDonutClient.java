package com.onxon.ogdonut;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Rewrites Donut SMP chat lines (tpa, pay) into the original look.
 * Everything else, including order messages, is left untouched.
 *
 * Debug build: logs every incoming chat line to latest.log with the prefix [OG DonutSMP]
 * so the exact server text can be checked against the patterns below.
 */
public class OgDonutClient implements ClientModInitializer {

    private static final Logger LOG = LoggerFactory.getLogger("OG DonutSMP");

    // "<name> sent you a tpahere request."
    private static final Pattern TPA_HERE = Pattern.compile("^(\\S+) sent you a tpahere request\\.$");
    // Server text: "You paid <name> $ 1 (+$ 1 tax)"  (tax part optional)
    private static final Pattern SENT_PAY = Pattern.compile(
            "^You paid (\\S+) \\$ ?([0-9][0-9,.]*[KMBTkmbt]?)(?: \\(\\+\\$ ?([0-9][0-9,.]*[KMBTkmbt]?) tax\\))?\\.?$");
    // Server text: "<name> paid you $ 1"
    private static final Pattern RECEIVED_PAY = Pattern.compile(
            "^(\\S+) paid you \\$ ?([0-9][0-9,.]*[KMBTkmbt]?)\\.?$");

    @Override
    public void onInitializeClient() {
        LOG.info("OG DonutSMP loaded");

        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            String text = message.getString();
            LOG.info("[OG DonutSMP] overlay={} text=[{}]", overlay, text);
            if (overlay) return true; // action bar / titles: leave alone

            Component rewritten = rewrite(text);
            LOG.info("[OG DonutSMP] matched={}", rewritten != null);
            if (rewritten == null) return true;

            // Cancel the original and re-post ours on the main thread.
            Minecraft client = Minecraft.getInstance();
            client.execute(() -> {
                if (client.gui != null) client.gui.getChat().addMessage(rewritten);
            });
            return false;
        });
    }

    static Component rewrite(String text) {
        Matcher m = TPA_HERE.matcher(text);
        if (m.matches()) {
            return Component.empty()
                    .append(Component.literal(m.group(1)).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" sent you a tpahere request.").withStyle(ChatFormatting.WHITE));
        }

        m = SENT_PAY.matcher(text);
        if (m.matches()) {
            MutableComponent out = Component.empty()
                    .append(Component.literal("You paid ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(m.group(1)).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" $" + m.group(2) + ".").withStyle(ChatFormatting.GREEN));
            if (m.group(3) != null) {
                out.append(Component.literal(" (+$" + m.group(3) + " tax)").withStyle(ChatFormatting.GRAY));
            }
            return out;
        }

        m = RECEIVED_PAY.matcher(text);
        if (m.matches()) {
            return Component.empty()
                    .append(Component.literal(m.group(1)).withStyle(ChatFormatting.AQUA))
                    .append(Component.literal(" paid you ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal("$" + m.group(2) + ".").withStyle(ChatFormatting.GREEN));
        }

        return null;
    }
}
