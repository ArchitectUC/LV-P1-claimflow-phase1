package com.sahyadri.claimflow.loader;

import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Runs the loader once at startup, only under the "loader" profile (see application-loader.yml). */
@Component
@Profile("loader")
public class ClientDataLoaderRunner implements ApplicationRunner {

    private final Path inputFile;
    private final ClientDataLoader loader;

    public ClientDataLoaderRunner(
            @Value("${claimflow.loader.input-file}") String inputFile,
            @Value("${claimflow.loader.charset}") String charset,
            @Value("${claimflow.loader.required-columns}") String[] requiredColumns,
            @Value("${claimflow.loader.expected-rows}") long expectedRows) {
        this.inputFile = Path.of(inputFile);
        this.loader = new ClientDataLoader(Charset.forName(charset), List.of(requiredColumns), expectedRows);
    }

    @Override
    public void run(ApplicationArguments args) {
        loader.load(inputFile);
    }
}
