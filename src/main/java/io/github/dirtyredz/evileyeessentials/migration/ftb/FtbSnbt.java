package io.github.dirtyredz.evileyeessentials.migration.ftb;

import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;

/**
 * Reader for the SNBT dialect FTB mods write ({@code ftbessentials/*.snbt}). It differs from vanilla SNBT:
 * entries may be separated by new lines instead of commas, {@code key = value} is accepted, {@code #} and
 * {@code //} lines are comments, and {@code true}/{@code false} are booleans (bytes). Numbers follow the
 * usual suffixes (b s L f d); a bare integer is an int, a bare decimal a double.
 */
public final class FtbSnbt {
    private final String text;
    private int pos;

    private FtbSnbt(String text) {
        this.text = text;
    }

    /** Parses a whole file whose root is a compound. */
    public static CompoundTag parse(String source) {
        FtbSnbt reader = new FtbSnbt(stripComments(source));
        char first = reader.nextSignificant();
        if (first != '{') {
            throw reader.error("expected '{' at the start");
        }
        CompoundTag root = reader.compound();
        reader.skipBlank();
        if (reader.pos < reader.text.length()) {
            throw reader.error("unexpected text after the root compound");
        }
        return root;
    }

    private static String stripComments(String source) {
        StringBuilder out = new StringBuilder(source.length());
        for (String line : source.split("\r?\n", -1)) {
            String trimmed = line.strip();
            if (!trimmed.startsWith("#") && !trimmed.startsWith("//")) {
                out.append(line);
            }
            out.append('\n');
        }
        return out.toString();
    }

    private Tag value(char first) {
        return switch (first) {
            case '"', '\'' -> StringTag.valueOf(quoted(first));
            case '{' -> compound();
            case '[' -> collection();
            default -> word(first);
        };
    }

    private CompoundTag compound() {
        CompoundTag tag = new CompoundTag();
        while (true) {
            char c = nextSignificant();
            if (c == '}') {
                return tag;
            }
            if (c == ',') {
                continue;
            }
            String key = c == '"' || c == '\'' ? quoted(c) : bareWord(c);
            char separator = nextSignificant();
            if (separator != ':' && separator != '=') {
                throw error("expected ':' after key '" + key + "'");
            }
            tag.put(key, value(nextSignificant()));
        }
    }

    private Tag collection() {
        int start = pos;
        char kind = nextSignificant();
        char semicolon = pos < text.length() ? nextSignificant() : 0;
        if (semicolon == ';' && "BbIiLl".indexOf(kind) >= 0) {
            return array(Character.toLowerCase(kind));
        }
        pos = start;
        ListTag list = new ListTag();
        while (true) {
            char c = nextSignificant();
            if (c == ']') {
                return list;
            }
            if (c == ',') {
                continue;
            }
            Tag element = value(c);
            if (!list.addTag(list.size(), element)) {
                throw error("a list mixes " + element.getType().getName() + " with other tag types");
            }
        }
    }

    private Tag array(char kind) {
        List<Long> values = new ArrayList<>();
        while (true) {
            char c = nextSignificant();
            if (c == ']') {
                break;
            }
            if (c == ',') {
                continue;
            }
            if (!(value(c) instanceof NumericTag number)) {
                throw error("typed arrays hold numbers only");
            }
            values.add(number.getAsLong());
        }
        return switch (kind) {
            case 'b' -> {
                byte[] bytes = new byte[values.size()];
                for (int i = 0; i < bytes.length; i++) {
                    bytes[i] = values.get(i).byteValue();
                }
                yield new ByteArrayTag(bytes);
            }
            case 'i' -> new IntArrayTag(values.stream().mapToInt(Long::intValue).toArray());
            default -> new LongArrayTag(values.stream().mapToLong(Long::longValue).toArray());
        };
    }

    private Tag word(char first) {
        String word = bareWord(first);
        return switch (word) {
            case "true" -> ByteTag.ONE;
            case "false" -> ByteTag.ZERO;
            default -> number(word);
        };
    }

    /** The number a word spells, or the word itself as a string. */
    static Tag number(String word) {
        if (word.isEmpty()) {
            return StringTag.valueOf(word);
        }
        char last = Character.toLowerCase(word.charAt(word.length() - 1));
        String body = word.substring(0, word.length() - 1);
        try {
            if (Character.isDigit(last)) {
                if (word.matches("[-+]?\\d+")) {
                    return IntTag.valueOf(Integer.parseInt(word));
                }
                return DoubleTag.valueOf(Double.parseDouble(word));
            }
            return switch (last) {
                case 'b' -> ByteTag.valueOf(Byte.parseByte(body));
                case 's' -> ShortTag.valueOf(Short.parseShort(body));
                case 'l' -> LongTag.valueOf(Long.parseLong(body));
                case 'f' -> FloatTag.valueOf(Float.parseFloat(body));
                case 'd' -> DoubleTag.valueOf(Double.parseDouble(body));
                default -> StringTag.valueOf(word);
            };
        } catch (NumberFormatException e) {
            return StringTag.valueOf(word);
        }
    }

    private String bareWord(char first) {
        if (!isWordChar(first)) {
            throw error("unexpected '" + first + "'");
        }
        int start = pos - 1;
        while (pos < text.length() && isWordChar(text.charAt(pos))) {
            pos++;
        }
        return text.substring(start, pos);
    }

    private static boolean isWordChar(char c) {
        return Character.isLetterOrDigit(c) || c == '.' || c == '_' || c == '-' || c == '+' || c == '∞';
    }

    private String quoted(char quote) {
        StringBuilder out = new StringBuilder();
        boolean escaped = false;
        while (true) {
            if (pos >= text.length()) {
                throw error("unterminated string");
            }
            char c = text.charAt(pos++);
            if (c == '\n') {
                throw error("line break inside a string");
            }
            if (escaped) {
                out.append(switch (c) {
                    case 't' -> '\t';
                    case 'b' -> '\b';
                    case 'n' -> '\n';
                    case 'r' -> '\r';
                    case 'f' -> '\f';
                    default -> c;
                });
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == quote) {
                return out.toString();
            } else {
                out.append(c);
            }
        }
    }

    private char nextSignificant() {
        skipBlank();
        if (pos >= text.length()) {
            throw error("unexpected end of file");
        }
        return text.charAt(pos++);
    }

    private void skipBlank() {
        while (pos < text.length() && text.charAt(pos) <= ' ') {
            pos++;
        }
    }

    private IllegalArgumentException error(String message) {
        int line = 1;
        for (int i = 0; i < Math.min(pos, text.length()); i++) {
            if (text.charAt(i) == '\n') {
                line++;
            }
        }
        return new IllegalArgumentException("SNBT line " + line + ": " + message);
    }
}
