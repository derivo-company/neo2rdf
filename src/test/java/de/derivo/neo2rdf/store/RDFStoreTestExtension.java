package de.derivo.neo2rdf.store;

/*-
 * #%L
 * neo2rdf
 * %%
 * Copyright (C) 2026 Derivo Company
 * %%
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * #L%
 */

import de.derivo.neo2rdf.Neo4jTestDBStub;
import de.derivo.neo2rdf.TestUtil;
import de.derivo.neo2rdf.conversion.Neo4jDBToTurtle;
import de.derivo.neo2rdf.conversion.config.ConversionConfig;
import org.apache.jena.riot.Lang;
import org.apache.jena.riot.RDFParser;
import org.apache.jena.riot.system.ErrorHandlerFactory;
import org.apache.jena.riot.system.StreamRDFLib;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.testcontainers.containers.Neo4jContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public class RDFStoreTestExtension extends RDF4JInMemoryStore
        implements BeforeAllCallback, BeforeEachCallback, AfterAllCallback {

    @SuppressWarnings("resource")
    private static final Neo4jContainer<?> neo4jContainer = new Neo4jContainer<>(DockerImageName.parse("neo4j:2026.01.4"))
            .withAdminPassword("password")
            .withReuse(true);

    static {
        neo4jContainer.start();
    }

    private final List<String> cypherCreateQueries;
    private Neo4jTestDBStub neo4jDBConnector;

    private Set<String> collectedNeo4jLabels = Collections.emptySet();
    private Set<String> collectedNeo4jRelationshipTypes = Collections.emptySet();
    private Set<String> collectedNeo4jPropertyKeys = Collections.emptySet();

    public RDFStoreTestExtension(List<String> cypherCreateQueries) {
        super(Collections.emptyList());
        this.cypherCreateQueries = cypherCreateQueries;
    }

    public RDFStoreTestExtension(List<String> cypherCreateQueries, boolean rdfsReasoning) {
        super(Collections.emptyList(), rdfsReasoning);
        this.cypherCreateQueries = cypherCreateQueries;
    }

    @Override
    public void beforeAll(ExtensionContext context) {
        Driver driver = GraphDatabase.driver(
                neo4jContainer.getBoltUrl(),
                AuthTokens.basic("neo4j", neo4jContainer.getAdminPassword())
        );

        this.neo4jDBConnector = new Neo4jTestDBStub(driver);

        neo4jDBConnector.clearDatabase();
        neo4jDBConnector.updateQuery(cypherCreateQueries);
    }

    @Override
    public void beforeEach(ExtensionContext extensionContext) {
        this.init(Collections.emptyList());
    }

    @Override
    public void afterAll(ExtensionContext context) {
        this.neo4jDBConnector.close();
        this.terminate();
    }

    public void convertAndImportIntoStore(String outputFileName, ConversionConfig config) {
        convertAndImportIntoStore(outputFileName, config, false);
    }

    public void convertAndImportIntoStore(String outputFileName, ConversionConfig config, boolean rdfsReasoning) {
        clearStore();

        File outputFile = TestUtil.getTempFile(outputFileName);
        outputFile.getParentFile().mkdirs();

        Neo4jDBToTurtle neo4jDBToTurtle;
        try {
            neo4jDBToTurtle = new Neo4jDBToTurtle(neo4jDBConnector, config, new FileOutputStream(outputFile));
            neo4jDBToTurtle.startProcessing();

            this.collectedNeo4jLabels = neo4jDBToTurtle.getDeployedNeo4jLabels();
            this.collectedNeo4jPropertyKeys = neo4jDBToTurtle.getDeployedPropertyKeys();
            this.collectedNeo4jRelationshipTypes = neo4jDBToTurtle.getDeployedRelationshipTypes();
        } catch (FileNotFoundException e) {
            throw new RuntimeException("Could not create output file for Turtle export", e);
        }

        // before materializeDataset, which overwrites the file with RDF4J output
        parseStrictlyWithJena(outputFile);

        if (rdfsReasoning) {
            materializeDataset(outputFile, outputFile);
        }

        this.importData(List.of(outputFile));
    }

    /**
     * RDF4J writes the Turtle and reads it back for the SPARQL assertions, so it would accept its own mistakes.
     * Jena's strict parser fails the test on any syntax error or warning, e.g. in RDF 1.2 triple terms.
     */
    private static void parseStrictlyWithJena(File turtleFile) {
        RDFParser.source(turtleFile.toPath())
                .lang(Lang.TURTLE)
                .errorHandler(ErrorHandlerFactory.errorHandlerStrict)
                .parse(StreamRDFLib.sinkNull());
    }

    public Neo4jTestDBStub getNeo4jDBConnector() {
        return neo4jDBConnector;
    }

    public Set<String> getCollectedNeo4jLabels() {
        return collectedNeo4jLabels;
    }

    public Set<String> getCollectedNeo4jRelationshipTypes() {
        return collectedNeo4jRelationshipTypes;
    }

    public Set<String> getCollectedNeo4jPropertyKeys() {
        return collectedNeo4jPropertyKeys;
    }
}
