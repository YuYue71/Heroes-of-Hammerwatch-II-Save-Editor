package app.hoh2.model;

public record Hero(long id, SaveBlock data, RunSnapshot run) {
    public Hero(long id,SaveBlock data) { this(id,data,RunSnapshot.absent()); }
}
