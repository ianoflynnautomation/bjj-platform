package com.bjjeire.api.config;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.bson.UuidRepresentation;
import org.bson.types.Decimal128;
import org.springframework.boot.mongodb.autoconfigure.MongoClientSettingsBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.ReadingConverter;
import org.springframework.data.convert.WritingConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;

@Configuration
public class MongoConfig {

    private static final DateTimeFormatter TIME_WRITE_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter TIME_READ_FORMAT = DateTimeFormatter.ofPattern("HH:mm[:ss]");

    @Bean
    MongoClientSettingsBuilderCustomizer mongoClientTimeouts() {
        // STANDARD (subtype 4): the event publication registry keys its documents by UUID (ADR-0017), and the driver
        // refuses to encode one without a representation. No other document stores a UUID.
        return settings -> settings.uuidRepresentation(UuidRepresentation.STANDARD)
                .applyToSocketSettings(
                        socket -> socket.connectTimeout(5, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS))
                .applyToClusterSettings(cluster -> cluster.serverSelectionTimeout(5, TimeUnit.SECONDS))
                .applyToConnectionPoolSettings(pool -> pool.maxSize(50).maxWaitTime(2, TimeUnit.SECONDS));
    }

    @Bean
    MongoCustomConversions mongoCustomConversions() {
        return new MongoCustomConversions(List.of(
                new BigDecimalWriteConverter(),
                new Decimal128BigDecimalReadConverter(),
                new StringBigDecimalReadConverter(),
                new DoubleBigDecimalReadConverter(),
                new LocalTimeWriteConverter(),
                new StringLocalTimeReadConverter()));
    }

    @WritingConverter
    public static class BigDecimalWriteConverter implements Converter<BigDecimal, Decimal128> {
        @Override
        public Decimal128 convert(BigDecimal source) {
            return new Decimal128(source);
        }
    }

    @ReadingConverter
    public static class Decimal128BigDecimalReadConverter implements Converter<Decimal128, BigDecimal> {
        @Override
        public BigDecimal convert(Decimal128 source) {
            return source.bigDecimalValue();
        }
    }

    @ReadingConverter
    public static class StringBigDecimalReadConverter implements Converter<String, BigDecimal> {
        @Override
        public BigDecimal convert(String source) {
            return new BigDecimal(source);
        }
    }

    @ReadingConverter
    public static class DoubleBigDecimalReadConverter implements Converter<Double, BigDecimal> {
        @Override
        public BigDecimal convert(Double source) {
            return BigDecimal.valueOf(source);
        }
    }

    @WritingConverter
    public static class LocalTimeWriteConverter implements Converter<LocalTime, String> {
        @Override
        public String convert(LocalTime source) {
            return source.format(TIME_WRITE_FORMAT);
        }
    }

    @ReadingConverter
    public static class StringLocalTimeReadConverter implements Converter<String, LocalTime> {
        @Override
        public LocalTime convert(String source) {
            return LocalTime.parse(source, TIME_READ_FORMAT);
        }
    }
}
