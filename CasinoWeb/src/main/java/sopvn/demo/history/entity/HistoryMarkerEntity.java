package sopvn.demo.history.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Marker entity for History persistence unit.
 *
 * This entity is never queried at runtime. It exists only so the History
 * EntityManagerFactory can bootstrap without scanning core/game entities
 * that belong to a different persistence unit.
 */
@Entity
@Table(name = "__history_marker__")
public class HistoryMarkerEntity {

    @Id
    private Long id;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}
