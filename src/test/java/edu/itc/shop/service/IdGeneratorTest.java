
package edu.itc.shop.service;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;

class IdGeneratorTest {

    private static final Set<String> generatedIds =
        ConcurrentHashMap.newKeySet();

    private IdGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new IdGenerator();
        generatedIds.clear();
    }

    @RepeatedTest(
        value = 200,
        name = "id {currentRepetition}/{totalRepetitions}"
    )
    void generatesUniqueOrderIds(RepetitionInfo repetitionInfo) {

        String id = generator.nextOrderId();

        assertTrue(
            id.matches("ORD-[0-9A-Z]{8}"),
            "Invalid ID at repetition "
                + repetitionInfo.getCurrentRepetition()
                + ": " + id
        );

        assertTrue(
            generatedIds.add(id),
            "Duplicate ID at repetition "
                + repetitionInfo.getCurrentRepetition()
                + ": " + id
        );
    }
}
