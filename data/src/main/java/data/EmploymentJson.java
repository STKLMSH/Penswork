package data;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class EmploymentJson {
    private final ObjectMapper mapper = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    public void write(Path file, List<EmploymentRecordData> records) throws IOException {
        checkRecords(records);
        mapper.writerWithDefaultPrettyPrinter().writeValue(file.toFile(), records);
    }

    public List<EmploymentRecordData> read(Path file) throws IOException {
        List<EmploymentRecordData> records =
                mapper.readValue(file.toFile(), new TypeReference<>() {});
        checkRecords(records);
        return List.copyOf(records);
    }

    private static void checkRecords(List<EmploymentRecordData> records) {
        if (records == null || records.isEmpty()) {
            throw new IllegalArgumentException("Требуется непустой список записей");
        }
        Set<Integer> ids = new HashSet<>();
        for (EmploymentRecordData record : records) {
            if (record == null) {
                throw new IllegalArgumentException("Запись отсутствует");
            }
            else if (!ids.add(record.id())) {
                throw new IllegalArgumentException ("ID повторяется");
            }
        }
    }
}
