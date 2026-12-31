package first.demacia.utils.log;

import java.io.File;
import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.reflect.Array;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import org.wpilib.datalog.DataLogReader;
import org.wpilib.datalog.DataLogRecord;
import org.wpilib.system.DataLogManager;

public class LogReader {
    private final Map<String, List<Entry>> groups = new HashMap<>();
    private final List<Entry> entries = new ArrayList<>();
    private final Map<Integer, ActiveLogData> active = new HashMap<>();
    private final Predicate<EntryInfo> filter;

    private LogReader(Predicate<EntryInfo> filter) {
        this.filter = filter != null ? filter : info -> true;
    }

    private record ActiveLogData(String type, List<Entry> targets, boolean grouped) {}
    public record EntryInfo(String name, String type, String metadata) {}

    public static class Entry {
        public String groupName;
        public String name;
        public List<EntryPoint> data = new ArrayList<>();

        public Entry(String groupName, String name) {
            this.groupName = groupName;
            this.name = name;
        }
    }

    public static class EntryPoint {
        public Object value;
        public long time;

        public EntryPoint(Object value, long time) {
            this.value = value;
            this.time = time;
        }
    }

    public static List<Entry> getEntries(boolean isLatestLog, Predicate<EntryInfo> filter) {
        return readSelected(isLatestLog, filter).entries;
    }

    public static Map<String, List<Entry>> getGroups(boolean isLatestLog, Predicate<EntryInfo> filter) {
        return readSelected(isLatestLog, filter).groups;
    }

    /** Reads a specific log without opening a file dialog or accessing robot hardware. */
    public static Map<String, List<Entry>> getGroups(File file, Predicate<EntryInfo> filter) {
        return read(file, filter).groups;
    }

    private static LogReader readSelected(boolean latest, Predicate<EntryInfo> filter) {
        try {
            return read(new File(latest ? loadLatestRobotLog() : LogFileChooser.selectFileFromComputer()), filter);
        } catch (IOException e) {
            System.err.println("Error selecting log file: " + e.getMessage());
            return new LogReader(filter);
        }
    }

    private static LogReader read(File file, Predicate<EntryInfo> filter) {
        LogReader result = new LogReader(filter);
        // Release the mapping immediately so the caller can replace or delete the file on Windows.
        try (FileChannel channel = FileChannel.open(file.toPath()); Arena arena = Arena.ofConfined()) {
            var bytes = channel.map(FileChannel.MapMode.READ_ONLY, 0, channel.size(), arena);
            var reader = new DataLogReader(bytes.asByteBuffer());
            if (!reader.isValid()) {
                throw new IOException("Invalid WPILOG header");
            }
            reader.forEach(result::readRecord);
            return result;
        } catch (IOException e) {
            System.err.println("Error reading " + file + ": " + e.getMessage());
            return new LogReader(filter);
        }
    }

    private static String loadLatestRobotLog() throws IOException {
        DataLogManager.getLog().flush();

        File latestLogFile = getLatestLogFile();
        if (latestLogFile == null) {
            throw new IOException("SysID Error: No .wpilog files found on the robot!");
        }

        System.out.println("SysID: Successfully found and loading latest log: " + latestLogFile.getAbsolutePath());

        return latestLogFile.getAbsolutePath(); 
    }

    private static File getLatestLogFile() {
        File logDir = new File(DataLogManager.getLogDir());
        if (!logDir.exists()) {
            return null;
        }
        
        File[] files = logDir.listFiles((dir, name) -> name.endsWith(".wpilog"));

        if (files == null || files.length == 0) {
            return null;
        }

        File latestFile = files[0];
        for (File file : files) {
            if (file.lastModified() > latestFile.lastModified()) {
                latestFile = file;
            }
        }
        return latestFile;
    }

    private void readRecord(DataLogRecord record) {
        if (record.isStart()) {
            register(record.getStartData());
        } else if (record.isFinish()) {
            active.remove(record.getFinishEntry());
        } else if (!record.isControl()) {
            ActiveLogData data = active.get(record.getEntry());
            if (data == null) return;
            Object value = switch (data.type()) {
                case "boolean" -> record.getBoolean();
                case "int64" -> record.getInteger();
                case "float" -> (double) record.getFloat();
                case "double" -> record.getDouble();
                case "string" -> record.getString();
                case "boolean[]" -> record.getBooleanArray();
                case "int64[]" -> record.getIntegerArray();
                case "float[]" -> record.getFloatArray();
                case "double[]" -> record.getDoubleArray();
                case "string[]" -> record.getStringArray();
                default -> null;
            };
            if (value == null) return;

            // WPILib 2027 reports nanoseconds. LogReader and the spreadsheet use microseconds.
            long time = record.getTimestamp() / 1000;
            if (!data.grouped()) {
                data.targets().getFirst().data.add(new EntryPoint(value, time));
                return;
            }
            int count = Math.min(Array.getLength(value), data.targets().size());
            for (int i = 0; i < count; i++) {
                Entry target = data.targets().get(i);
                if (target == null) continue;
                Object field = Array.get(value, i);
                if (field instanceof Float f) field = f.doubleValue();
                target.data.add(new EntryPoint(field, time));
            }
        }
    }

    private void register(DataLogRecord.StartRecordData start) {
        active.remove(start.entry);
        String name = start.name;
        String type = start.type;
        String metadata = start.metadata;
        if (name.startsWith("Telemetry/replay/")) return;

        List<Entry> targets = new ArrayList<>();
        List<String> fields = type.equals("double[]") ? FileGroup.parseFields(metadata) : null;
        boolean legacy = type.endsWith("[]") && name.contains(":") && !name.startsWith("Telemetry/")
                && !name.startsWith("Tunables/");
        if (fields != null) {
            // Keep placeholders for filtered fields so array indices still match the recorded order.
            for (String field : fields) {
                targets.add(addEntry(new EntryInfo(name + "/" + field, "double", metadata), name, field));
            }
        } else if (legacy) {
            registerLegacyGroups(name, type, metadata, targets);
        } else {
            if (!metadata.startsWith("{") && metadata.contains("replay")) return;
            int slash = name.lastIndexOf('/');
            String group = slash < 0 ? "" : name.substring(0, slash);
            if (!metadata.isEmpty() && !metadata.startsWith("{")) group = metadata + "/" + group;
            targets.add(addEntry(new EntryInfo(name, type, metadata), group, name.substring(slash + 1)));
        }
        if (targets.stream().anyMatch(entry -> entry != null)) {
            active.put(start.entry, new ActiveLogData(type, targets, fields != null || legacy));
        }
    }

    /** Older logs encode multiple groups in the name, e.g. Double/arm:pos,vel|lift:pos. */
    private void registerLegacyGroups(String name, String type, String metadata, List<Entry> targets) {
        String[] names = name.replaceFirst("^(Float|Double|Boolean|String)/", "").split("\\|");
        String[] tags = metadata.split("\\|");
        for (int i = 0; i < names.length; i++) {
            String[] parts = names[i].split(":", 2);
            if (parts.length != 2) continue;
            String base = parts[0].trim();
            String tag = i < tags.length ? tags[i].trim() : "";
            String group = tag.isEmpty() ? base : tag + "/" + base;
            for (String field : parts[1].split(",")) {
                field = field.trim();
                targets.add(addEntry(new EntryInfo(base + "/" + field, type.replace("[]", ""), tag), group, field));
            }
        }
    }

    private Entry addEntry(EntryInfo info, String group, String field) {
        if (!filter.test(info)) return null;
        Entry entry = new Entry(group, field);
        entries.add(entry);
        groups.computeIfAbsent(group, key -> new ArrayList<>()).add(entry);
        return entry;
    }
}
