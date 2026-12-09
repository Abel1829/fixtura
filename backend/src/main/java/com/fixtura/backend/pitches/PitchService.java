package com.fixtura.backend.pitches;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

// Every method takes the id of the owner, and only works on the pitches of that owner.
@Service
public class PitchService {

    static final int MAX_NAME_LENGTH = 100;
    static final int MAX_LOCATION_LENGTH = 150;

    private final PitchRepository pitches;

    public PitchService(PitchRepository pitches) {
        this.pitches = pitches;
    }

    @Transactional
    public Pitch create(Long ownerId, String name, String locationName) {
        String cleanName = clean(name, "The name", MAX_NAME_LENGTH);
        String cleanLocation = clean(locationName, "The location", MAX_LOCATION_LENGTH);

        if (pitches.existsByOwnerIdAndNameIgnoreCase(ownerId, cleanName)) {
            throw new PitchNameAlreadyUsedException(cleanName);
        }
        return pitches.save(new Pitch(ownerId, cleanName, cleanLocation));
    }

    @Transactional(readOnly = true)
    public List<Pitch> list(Long ownerId) {
        return pitches.findByOwnerIdOrderByName(ownerId);
    }

    @Transactional(readOnly = true)
    public Pitch get(Long ownerId, Long id) {
        return pitches.findByIdAndOwnerId(id, ownerId).orElseThrow(PitchNotFoundException::new);
    }

    @Transactional
    public Pitch update(Long ownerId, Long id, String name, String locationName) {
        Pitch pitch = get(ownerId, id);
        String cleanName = clean(name, "The name", MAX_NAME_LENGTH);
        String cleanLocation = clean(locationName, "The location", MAX_LOCATION_LENGTH);

        if (pitches.existsByOwnerIdAndNameIgnoreCaseAndIdNot(ownerId, cleanName, id)) {
            throw new PitchNameAlreadyUsedException(cleanName);
        }
        pitch.change(cleanName, cleanLocation);
        return pitch;
    }

    // The database refuses to delete a pitch that a tournament uses. The flush sends the delete
    // at once, so that the refusal is seen here and can be turned into a clear message.
    @Transactional
    public void delete(Long ownerId, Long id) {
        Pitch pitch = get(ownerId, id);
        try {
            pitches.delete(pitch);
            pitches.flush();
        } catch (DataIntegrityViolationException exception) {
            throw new PitchInUseException();
        }
    }

    private String clean(String value, String label, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new InvalidPitchException(label + " must not be empty");
        }
        String clean = value.trim();
        if (clean.length() > maxLength) {
            throw new InvalidPitchException(label + " must have at most " + maxLength + " characters");
        }
        return clean;
    }
}
