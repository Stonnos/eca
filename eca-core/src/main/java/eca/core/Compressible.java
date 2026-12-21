package eca.core;

/**
 * Indicates that a classifier, ensemble, or experiment supports compacting its internal state
 * prior to serialization by stripping heavy training or evaluation datasets while preserving
 * attribute headers, learned weights, and evaluation metrics required for inference.
 *
 * @author Roman Batygin
 */
public interface Compressible {

    /**
     * Compacts the object state by clearing heavy dataset instances (e.g., via {@code Instances.delete()})
     * while retaining attribute metadata and learned model parameters.
     * <p>
     * <b>Note:</b> This operation mutates the internal state in-place and should only be invoked
     * after all evaluation metrics and visualizations that depend on raw data have been computed.
     */
    void compress();
}