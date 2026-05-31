package ru.mifi.otpguard.delivery;

public interface DeliveryChannel {
    boolean dispatch(String destination, String code);
    String channelName();
}
