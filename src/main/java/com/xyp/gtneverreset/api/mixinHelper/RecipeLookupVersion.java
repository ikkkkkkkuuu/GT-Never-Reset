package com.xyp.gtneverreset.api.mixinHelper;

/** Identifies the current GT recipe trie and additions made since it was built. */
public interface RecipeLookupVersion {

    Object gtnr$getLookupIdentity();

    long gtnr$getLookupRevision();
}
