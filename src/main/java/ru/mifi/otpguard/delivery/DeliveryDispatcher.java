package ru.mifi.otpguard.delivery;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

public class DeliveryDispatcher {

    private static final Logger log = LoggerFactory.getLogger(DeliveryDispatcher.class);

    private final Map<String, DeliveryChannel> channels = new HashMap<>();

    public DeliveryDispatcher() {
        register(new MailDeliveryChannel());
        register(new SmsDeliveryChannel());
        register(new TelegramDeliveryChannel());
        register(new FileDeliveryChannel());
    }

    private void register(DeliveryChannel channel) {
        channels.put(channel.channelName().toUpperCase(), channel);
        log.debug("Registered delivery channel: {}", channel.channelName());
    }

    public boolean dispatch(String channelName, String destination, String code) {
        DeliveryChannel ch = channels.get(channelName.toUpperCase());
        if (ch == null) {
            log.error("Unknown delivery channel: {}", channelName);
            return false;
        }
        return ch.dispatch(destination, code);
    }

    public String[] availableChannels() {
        return channels.keySet().toArray(new String[0]);
    }
}
