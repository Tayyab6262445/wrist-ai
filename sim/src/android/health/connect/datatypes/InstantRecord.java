package android.health.connect.datatypes;import java.time.Instant;public abstract class InstantRecord extends Record{public Instant getTime(){return Instant.ofEpochMilli(a);}}
