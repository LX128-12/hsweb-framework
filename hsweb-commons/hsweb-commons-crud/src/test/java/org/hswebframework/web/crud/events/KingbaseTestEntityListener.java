package org.hswebframework.web.crud.events;

import org.hswebframework.web.crud.entity.EventTestEntity;
import org.springframework.context.event.EventListener;
import reactor.core.publisher.Mono;

import java.util.LinkedHashMap;
import java.util.Map;

/** Reuses the official listener; additionally snapshots the actual before-update data. */
public class KingbaseTestEntityListener extends TestEntityListener {
    final Map<String, EventTestEntity> beforeById = new LinkedHashMap<>();

    @Override
    void reset() {
        super.reset();
        beforeById.clear();
    }

    @Override
    @EventListener
    public void handleBeforeDelete(EntityBeforeModifyEvent<EventTestEntity> event) {
        super.handleBeforeDelete(event);
        event.async(Mono.fromRunnable(() -> event.getBefore().forEach(entity -> {
            EventTestEntity snapshot = EventTestEntity.of(entity.getName(), entity.getAge());
            snapshot.setId(entity.getId());
            beforeById.put(entity.getId(), snapshot);
        })));
    }
}
