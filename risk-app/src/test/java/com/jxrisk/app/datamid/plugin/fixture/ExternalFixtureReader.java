package com.jxrisk.app.datamid.plugin.fixture;

import com.jxdatamid.spi.etl.EtlReaderSpi;

import java.util.List;

/**
 * External plugin fixture jar provider used by unit tests.
 */
public class ExternalFixtureReader implements EtlReaderSpi {

    public static final String ID = "external-fixture-reader";

    @Override
    public String readerId() {
        return ID;
    }

    @Override
    public ReadResult readChunk(ReadRequest request) {
        return new ReadResult(List.of(), List.of(), request.offset(), false, 0L, List.of());
    }
}
