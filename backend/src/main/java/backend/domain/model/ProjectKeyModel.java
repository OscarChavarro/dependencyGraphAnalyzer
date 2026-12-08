package backend.domain.model;

/**
 * Identifies a loaded project across catalogs: catalog ids are only unique per generator, and the
 * Debian analysis has no catalog entry, so the frontend gives it a fixed id.
 */
public record ProjectKeyModel(GraphModelGenerator generator, String projectId) {
}
