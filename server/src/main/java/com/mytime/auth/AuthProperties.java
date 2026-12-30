package com.mytime.auth;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("mytime.auth")
public record AuthProperties(String mailFrom, List<String> googleClientIds, List<String> appleClientIds) {
}
