package com.sahyadri.claimflow.loader;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Boots the real application in read-only loader-check mode: no database or broker. */
@SpringBootTest
@ActiveProfiles("loader-check")
@ExtendWith(OutputCaptureExtension.class)
class ClientDataLoaderRunnerTest {

    @TempDir
    static Path dir;

    @DynamicPropertySource
    static void inputFile(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.writeString(dir.resolve("test.csv"), "POL_NO,REG_NO,MOBILE\nP1,R1,M1\n");
        registry.add("claimflow.loader.input-file", file::toString);
    }

    @Autowired
    private ApplicationContext context;

    @Autowired
    private ClientDataLoaderRunner runner;

    @Test
    void hasNoDatabaseOrBrokerBeans() {
        assertThat(context.getBeansOfType(DataSource.class)).isEmpty();
        assertThat(context.getBeansOfType(Flyway.class)).isEmpty();
        assertThat(context.getBeansOfType(ConnectionFactory.class)).isEmpty();
    }

    @Test
    void logsTheSummary(CapturedOutput output) {
        runner.run(null);

        assertThat(output).contains("Total columns: 3", "Total data rows: 1",
                "Database persistence: DISABLED", "ROW COUNT DISCREPANCY");
    }
}
