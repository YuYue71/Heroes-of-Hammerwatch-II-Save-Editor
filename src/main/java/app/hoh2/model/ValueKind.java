package app.hoh2.model;

public enum ValueKind {
    OBJECT, ARRAY, INT32, INT64, STRING, FLOAT32, FLOAT64, BOOLEAN, OPAQUE;
    public boolean editable() { return this != OBJECT && this != ARRAY && this != OPAQUE; }
}
