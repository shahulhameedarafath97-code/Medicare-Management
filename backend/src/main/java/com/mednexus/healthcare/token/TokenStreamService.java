package com.mednexus.healthcare.token;

import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class TokenStreamService {

    private final Map<UUID, List<SseEmitter>> hospitalEmitters = new ConcurrentHashMap<>();

    public SseEmitter subscribe(UUID hospitalId) {
        SseEmitter emitter = new SseEmitter(0L);
        hospitalEmitters.computeIfAbsent(hospitalId, k -> new CopyOnWriteArrayList<>()).add(emitter);
        emitter.onCompletion(() -> remove(hospitalId, emitter));
        emitter.onTimeout(() -> remove(hospitalId, emitter));
        emitter.onError(e -> remove(hospitalId, emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data("subscribed"));
        } catch (IOException ignored) {
            remove(hospitalId, emitter);
        }
        return emitter;
    }

    public void broadcastQueueUpdate(UUID hospitalId, Object payload) {
        List<SseEmitter> list = hospitalEmitters.get(hospitalId);
        if (list == null || list.isEmpty()) return;
        for (SseEmitter emitter : list) {
            try {
                emitter.send(SseEmitter.event().name("token_update").data(payload));
            } catch (IOException e) {
                remove(hospitalId, emitter);
            }
        }
    }

    private void remove(UUID hospitalId, SseEmitter emitter) {
        List<SseEmitter> list = hospitalEmitters.get(hospitalId);
        if (list != null) {
            list.remove(emitter);
        }
    }
}
