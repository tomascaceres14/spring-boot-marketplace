package com.tomasdev.localmarket.dev;

import com.mongodb.ConnectionString;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DevDataSeederUnitTest {

    @ParameterizedTest
    @ValueSource(strings = {"mongodb://localhost:27017/a", "mongodb://127.0.0.1/a"})
    void allowsLocalDatabases(String uri) {
        assertThatCode(() -> DevDataSeeder.requireLocalDatabase(new ConnectionString(uri))).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"mongodb://db.example.com/a", "mongodb://localhost,db.example.com/a", "mongodb://localhost.example.com/a"})
    void refusesToEraseRemoteDatabases(String uri) {
        assertThatThrownBy(() -> DevDataSeeder.requireLocalDatabase(new ConnectionString(uri)))
                .isInstanceOf(IllegalStateException.class);
    }
}
