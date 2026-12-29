package app.singroom.mic;

import android.os.Bundle;

import java.util.ArrayList;

final class SongQueue {
    private final ArrayList<Bundle> entries;

    SongQueue(Bundle saved) {
        ArrayList<Bundle> restored = saved == null ? null : saved.getParcelableArrayList("upNext");
        entries = restored == null ? new ArrayList<>() : new ArrayList<>(restored);
    }

    void save(Bundle out) {
        out.putParcelableArrayList("upNext", new ArrayList<>(entries));
    }

    int size() {
        return entries.size();
    }

    void add(String id, String name) {
        Bundle entry = new Bundle();
        entry.putString("id", id);
        entry.putString("label", name.trim().isEmpty() ? id : name.trim());
        entries.add(entry);
    }

    String label(int index) {
        return entries.get(index).getString("label");
    }

    String videoAt(int index) {
        return entries.get(index).getString("id");
    }

    String take(int index) {
        return entries.remove(index).getString("id");
    }

    void moveFirst(int index) {
        entries.add(0, entries.remove(index));
    }
}
