package name.ulbricht.locale.explorer.time;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

/// How a local date-time maps onto a time zone.
///
/// @param kind     whether the local date-time is normal, in a gap or in an overlap
/// @param resolved the date-time as resolved by [ZonedDateTime#ofLocal(LocalDateTime, ZoneId, ZoneOffset)]
public record LocalTimeResolution(Kind kind, ZonedDateTime resolved) {

    /// The relation of a local date-time to the transitions of a zone.
    public enum Kind {
        /// Exactly one valid offset.
        NORMAL,
        /// No valid offset; the local time is skipped, typically when daylight saving time starts.
        GAP,
        /// Two valid offsets; the local time occurs twice, typically when daylight saving time ends.
        OVERLAP
    }

    /// Classifies a local date-time in a zone; in an overlap, the earlier offset is used.
    ///
    /// @param dateTime the local date-time
    /// @param zone     the zone
    /// @return the classification and the resolved date-time
    public static LocalTimeResolution of(final LocalDateTime dateTime, final ZoneId zone) {
        return of(dateTime, zone, null);
    }

    /// Classifies a local date-time in a zone.
    ///
    /// @param dateTime        the local date-time
    /// @param zone            the zone
    /// @param preferredOffset the offset to use in an overlap, or `null` for the earlier one
    /// @return the classification and the resolved date-time
    public static LocalTimeResolution of(final LocalDateTime dateTime, final ZoneId zone,
                                         final ZoneOffset preferredOffset) {
        final var validOffsets = zone.getRules().getValidOffsets(dateTime);
        final var kind = switch (validOffsets.size()) {
            case 0 -> Kind.GAP;
            case 1 -> Kind.NORMAL;
            default -> Kind.OVERLAP;
        };
        return new LocalTimeResolution(kind, ZonedDateTime.ofLocal(dateTime, zone, preferredOffset));
    }

    /// Returns the offset in effect for the resolved date-time.
    ///
    /// @return the offset
    public ZoneOffset offset() {
        return this.resolved.getOffset();
    }

    /// Returns whether the local time occurs twice and the later of the two offsets is used.
    ///
    /// @return `true` for the second occurrence in an overlap
    public boolean isLaterOffset() {
        return this.kind == Kind.OVERLAP && !this.resolved.equals(this.resolved.withEarlierOffsetAtOverlap());
    }
}
