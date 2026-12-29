package com.jxrisk.recon;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * CLI entry point for the financial precision reconciliation tool.
 *
 * <p>Exit codes: {@code 0} all passed, {@code 1} allowed precision-tail WARN only,
 * {@code 2} blocker / unapproved known fix / over-threshold tail, {@code 3} configuration
 * or input file error.</p>
 */
public final class ReconCliMain {

    public static final int EXIT_OK = 0;
    public static final int EXIT_WARN = 1;
    public static final int EXIT_BLOCKER = 2;
    public static final int EXIT_CONFIG_ERROR = 3;

    private ReconCliMain() {
    }

    public static void main(String[] args) {
        int exitCode = run(args);
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    public static int run(String[] args) {
        try {
            Arguments arguments = parseArguments(args);
            ManifestModel.Manifest manifest = ManifestModel.load(Path.of(arguments.manifest()));
            ToleranceProfile baseProfile = ToleranceProfile.defaults();
            DiffEngine engine = new DiffEngine();
            List<DiffEngine.CaseResult> results = new ArrayList<>();
            for (ManifestModel.CaseSpec spec : manifest.cases()) {
                Path schemaPath = manifest.baseDir().resolve(spec.schemaFile());
                ManifestModel.Schema schema = ManifestModel.loadSchema(schemaPath);
                List<Map<String, Object>> oldRows = DataNormalizer.readRows(
                        manifest.baseDir().resolve(spec.oldFile()), spec.dataFormat());
                List<Map<String, Object>> newRows = DataNormalizer.readRows(
                        manifest.baseDir().resolve(spec.newFile()), spec.dataFormat());
                ToleranceProfile profile = baseProfile.withOverrides(spec.toleranceProfile());
                DiffEngine.CaseResult result = engine.compare(
                        spec, schema, oldRows, newRows, profile, manifest.approvedKnownBugs(),
                        manifest.maxTailRatio().doubleValue(), manifest.maxTailRows());
                results.add(result);
            }
            Instant finishedAt = Instant.now();
            Instant startedAt = finishedAt;
            Path outputDir = Path.of(arguments.outputDir()).toAbsolutePath().normalize();
            int exitCode = ReportWriter.write(outputDir, manifest, results, startedAt, finishedAt);
            printSummary(results, outputDir, exitCode);
            return exitCode;
        } catch (ManifestModel.ConfigException ex) {
            System.err.println("CONFIG_ERROR: " + ex.getMessage());
            return EXIT_CONFIG_ERROR;
        } catch (RuntimeException ex) {
            System.err.println("CONFIG_ERROR: " + ex.getMessage());
            return EXIT_CONFIG_ERROR;
        }
    }

    private static void printSummary(List<DiffEngine.CaseResult> results, Path outputDir, int exitCode) {
        int blockers = 0;
        int tails = 0;
        int known = 0;
        for (DiffEngine.CaseResult result : results) {
            blockers += result.blockers();
            tails += result.tails();
            known += result.knownBugs();
        }
        System.out.println("Reconciliation finished: cases=" + results.size()
                + ", blockers=" + blockers + ", knownBugs=" + known + ", tails=" + tails
                + ", exitCode=" + exitCode + ", reportDir=" + outputDir);
        for (DiffEngine.CaseResult result : results) {
            System.out.println("  " + result.caseId() + " status=" + result.status()
                    + " blockers=" + result.blockers() + " knownBugs=" + result.knownBugs()
                    + " tails=" + result.tails());
        }
    }

    private static Arguments parseArguments(String[] args) {
        String manifest = null;
        String outputDir = "target/recon-report";
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if (arg == null) {
                    continue;
                }
                if (arg.startsWith("--manifest=")) {
                    manifest = arg.substring("--manifest=".length());
                } else if ("--manifest".equals(arg)) {
                    if (i + 1 < args.length) {
                        manifest = args[++i];
                    }
                } else if (arg.startsWith("--output-dir=")) {
                    outputDir = arg.substring("--output-dir=".length());
                } else if ("--output-dir".equals(arg)) {
                    if (i + 1 < args.length) {
                        outputDir = args[++i];
                    }
                } else if (arg.startsWith("--mode=") || arg.startsWith("--report-format=")
                        || arg.startsWith("--fail-on=") || arg.startsWith("--max-warn-ratio=")
                        || arg.startsWith("--timezone=")) {
                    // accepted for forward-compatible CLI contracts; defaults follow manifest
                }
            }
        }
        if (manifest == null || manifest.isBlank()) {
            throw new ManifestModel.ConfigException("missing required argument --manifest <path>");
        }
        if (outputDir == null || outputDir.isBlank()) {
            throw new ManifestModel.ConfigException("--output-dir must not be blank");
        }
        return new Arguments(manifest, outputDir);
    }

    private record Arguments(String manifest, String outputDir) {
    }
}
