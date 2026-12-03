package first.demacia.utils.log;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;

import org.junit.jupiter.api.Test;

class FileGroupTest {
  @Test
  void namesAreWrittenAsAJsonArray() {
    assertEquals("[\"Position\",\"Wanted Value\"]", FileGroup.toJson(List.of("Position", "Wanted Value")));
  }

  @Test
  void namesAreReadBackFromTheMetadata() {
    List<String> names = List.of("Position", "a,b", "say \"hi\"", "back\\slash", "tab\there");

    assertEquals(names, FileGroup.parseFields("{\"fields\":" + FileGroup.toJson(names) + "}"));
  }

  @Test
  void otherPropertiesAndSpacesAreIgnored() {
    assertEquals(List.of("Position", "Velocity"),
        FileGroup.parseFields("{\"unit\":\"m\", \"fields\" : [ \"Position\" , \"Velocity\" ] }"));
  }

  @Test
  void metadataWithoutFieldsIsNotAGroup() {
    assertNull(FileGroup.parseFields("{}"));
    assertNull(FileGroup.parseFields(""));
    assertNull(FileGroup.parseFields("{\"fields\":[\"Position\""));
  }
}
