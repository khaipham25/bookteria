package com.devteria.post.service;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

@Component
public class DateTimeFormatterService {
    public String format(Instant instant) {
        long elapseSeconds = ChronoUnit.SECONDS.between(instant, Instant.now());
        if (elapseSeconds < 60) {
            return elapseSeconds + " seconds";
        } else if (elapseSeconds < 3600) {
            long elapseMinutes = ChronoUnit.MINUTES.between(instant, Instant.now());
            return elapseMinutes + " minutes";
        } else if (elapseSeconds < 86400) {
            long elapseHours = ChronoUnit.HOURS.between(instant, Instant.now());
            return elapseHours + " hours";
        }
        LocalDateTime localDateTime = instant.atZone(ZoneId.systemDefault()).toLocalDateTime();
        DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ISO_DATE;
        return localDateTime.format(dateTimeFormatter);
    }
}
