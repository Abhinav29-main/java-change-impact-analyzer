package dev.impact;

import picocli.CommandLine;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

@CommandLine.Command(name="impact", mixinStandardHelpOptions=true, version="java-change-impact-analyzer 1.0.0", description="Estimate Java source and test impact using parsed source references.")
public final class Main implements Callable<Integer> {
    @CommandLine.Option(names="--root", description="Project root (default: current directory)") Path root=Path.of(".");
    @CommandLine.Option(names="--changed", required=true, arity="1..*", description="Changed Java file paths, relative to root or absolute") List<Path> changed=new ArrayList<>();
    @Override public Integer call() {
        try {
            var impacts=new Analyzer().analyze(root,changed);
            if(impacts.isEmpty()){System.out.println("No downstream source impacts detected.");return 0;}
            System.out.println("Impacted files (estimated; source references only):");
            for(var i:impacts){System.out.printf("%s  [distance=%d, confidence=%s] %s%n",i.file(),i.distance(),i.confidence(),i.reason());System.out.println("  path: "+String.join(" -> ",i.path()));}
            System.out.println("Note: no build-model, method-level, reflection, generated-code, or full symbol-resolution analysis.");
            return 0;
        } catch(Exception e){System.err.println("Analysis failed: "+e.getMessage());return 2;}
    }
    public static void main(String[] args){System.exit(new CommandLine(new Main()).execute(args));}
}
