package ua.agency.entries;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CastingEntryTest {
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void browserFormUsesStringIdsAndUkrainianStatus() throws Exception {
        CastingEntry entry = json.readValue("""
                {"casting_id":"12","model_id":"3","status":"Резерв"}
                """, CastingEntry.class);
        assertEquals(new CastingEntry(null, 12L, 3L, EntryStatus.RESERVE), entry);
    }

    @Test
    void listResponseKeepsTheFieldNamesUsedByTheBrowser() throws Exception {
        CastingEntry entry = new CastingEntry(8L, 12L, 3L, EntryStatus.APPROVED);
        assertEquals(json.readTree("""
                {"id":8,"casting_id":12,"model_id":3,"status":"Затверджено"}
                """), json.readTree(json.writeValueAsBytes(entry)));
    }

    @Test
    void unknownStatusIsRejectedBeforeTheEntryIsWritten() {
        assertThrows(JsonProcessingException.class, () -> json.readValue("""
                {"casting_id":12,"model_id":3,"status":"не визначено"}
                """, CastingEntry.class));
    }

    @Test
    void anEntryMustIdentifyBothCastingAndModel() {
        assertThrows(IllegalArgumentException.class, () -> new CastingEntry(null, 12L, null, EntryStatus.SUBMITTED));
        assertThrows(IllegalArgumentException.class, () -> new CastingEntry(null, null, 3L, EntryStatus.SUBMITTED));
    }
}
