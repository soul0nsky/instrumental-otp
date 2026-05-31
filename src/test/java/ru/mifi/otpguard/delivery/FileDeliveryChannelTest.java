package ru.mifi.otpguard.delivery;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileDeliveryChannelTest {

    @TempDir
    Path tempDir;

    @Test
    void dispatch_createsFile_whenNotExists() throws IOException {
        Path outputFile = tempDir.resolve("otp_codes.txt");
        FileDeliveryChannel channel = new FileDeliveryChannel(outputFile);

        boolean result = channel.dispatch("alice", "123456");

        assertTrue(result);
        assertTrue(Files.exists(outputFile));
    }

    @Test
    void dispatch_appendsLine_containingDestinationAndCode() throws IOException {
        Path outputFile = tempDir.resolve("otp_codes.txt");
        FileDeliveryChannel channel = new FileDeliveryChannel(outputFile);

        channel.dispatch("alice", "654321");

        String content = Files.readString(outputFile);
        assertTrue(content.contains("alice"), "line must contain destination");
        assertTrue(content.contains("654321"), "line must contain code");
    }

    @Test
    void dispatch_appendsMultipleLines() throws IOException {
        Path outputFile = tempDir.resolve("otp_codes.txt");
        FileDeliveryChannel channel = new FileDeliveryChannel(outputFile);

        channel.dispatch("user1", "111111");
        channel.dispatch("user2", "222222");

        String content = Files.readString(outputFile);
        assertTrue(content.contains("user1"));
        assertTrue(content.contains("user2"));
        assertTrue(content.contains("111111"));
        assertTrue(content.contains("222222"));
    }

    @Test
    void channelName_returnsFile() {
        FileDeliveryChannel channel = new FileDeliveryChannel(tempDir.resolve("x.txt"));
        assertEquals("FILE", channel.channelName());
    }
}
