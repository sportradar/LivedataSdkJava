/***************************************************************
 * Copyright (c) 2013, Sportradar AG                           *
 ***************************************************************/

package com.sportradar.livedata.sdk.common;

import com.sportradar.livedata.sdk.common.exceptions.InvalidPropertyException;
import com.sportradar.livedata.sdk.common.exceptions.MissingPropertyException;
import com.sportradar.livedata.sdk.common.settings.LimiterData;
import com.sportradar.livedata.sdk.common.settings.PropertiesParser;
import org.joda.time.Duration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Properties;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 *
 */
class PropertiesParserTest {

    @Test
    void getDurationProperty_Full_String_Test() throws MissingPropertyException {
        PropertiesParser propertiesParser = new PropertiesParser(new Properties());
        propertiesParser.setProperty("duration", "11:23:13:05.337");
        Duration duration = propertiesParser.getDurationProperty("duration");
        assertThat(duration.getMillis()).isEqualTo(1033985337L);
    }


    @Test
    void getDurationProperty_No_Miliseconds_Test() throws MissingPropertyException {
        PropertiesParser propertiesParser = new PropertiesParser(new Properties());
        propertiesParser.setProperty("duration", "11:23:13:05");
        Duration duration = propertiesParser.getDurationProperty("duration");
        assertThat(duration.getMillis()).isEqualTo(1033985000L);
    }


    @Test
    void getLimitersProperty_Multiple_Test() throws MissingPropertyException, InvalidPropertyException {
        PropertiesParser propertiesParser = new PropertiesParser(new Properties());
        propertiesParser.setProperty("limiters", "\"10;00:00:00:01\",\"100;00:00:00:05\",\"1000;00:00:01:00\"");
        List<LimiterData> result = propertiesParser.getLimitersProperty("limiters");
        assertThat(result).containsExactly(
                new LimiterData(10, Duration.standardSeconds(1), "name"),
                new LimiterData(100, Duration.standardSeconds(5), "name"),
                new LimiterData(1000, Duration.standardMinutes(1), "name"));
    }

    @Test
    void getLimitersProperty_Single_Test() throws MissingPropertyException, InvalidPropertyException {
        PropertiesParser propertiesParser = new PropertiesParser(new Properties());
        propertiesParser.setProperty("limiters", "\"10;00:00:00:01\"");
        List<LimiterData> result = propertiesParser.getLimitersProperty("limiters");
        assertThat(result).containsExactly(new LimiterData(10, Duration.standardSeconds(1), "name"));
    }

    @Test
    void parseCSVProperty_Null_Test() {
        PropertiesParser propertiesParser = new PropertiesParser(new Properties());
        String key = null;
        assertThrows(IllegalArgumentException.class, () ->
            propertiesParser.parseCSVProperty(key)
        );
    }

    @Test
    void parseCSVProperty_Empty_Test() throws Exception {
        PropertiesParser propertiesParser = new PropertiesParser(new Properties());
        String value = "";
        propertiesParser.setProperty("languages", value);
        Set<String> result = propertiesParser.parseCSVProperty("languages");
        assertThat(result).isNotEmpty();
    }

    @Test
    void parseCSVProperty_OK_Test() throws Exception {
        PropertiesParser propertiesParser = new PropertiesParser(new Properties());
        String value = "en,de,ru,de,en";
        propertiesParser.setProperty("languages", value);
        Set<String> result = propertiesParser.parseCSVProperty("languages");
        assertThat(result).containsExactlyInAnyOrder("en", "de", "ru");
    }
}
