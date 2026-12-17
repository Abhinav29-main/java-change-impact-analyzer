package dev.impact;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/** Source-level impact analysis. It does not perform Java symbol resolution. */
public final class Analyzer {
    public record Impact(String file, int distance, String confidence, List<String> path, String reason) {}
    private record Source(Path path, String packageName, Set<String> declarations, Set<String> references, boolean test) {}

    public List<Impact> analyze(Path root, Collection<Path> changed) throws IOException {
        Path base = root.toAbsolutePath().normalize();
        List<Source> sources = new ArrayList<>();
        JavaParser parser = new JavaParser(new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.BLEEDING_EDGE));
        try (Stream<Path> files = Files.walk(base)) {
            for (Path file : files.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".java") && !p.toString().contains("\\target\\") && !p.toString().contains("/target/")).toList()) {
                Optional<CompilationUnit> parsed = parser.parse(file).getResult();
                if (parsed.isEmpty()) continue;
                CompilationUnit cu = parsed.get();
                String pkg = cu.getPackageDeclaration().map(p -> p.getNameAsString()).orElse("");
                Set<String> declarations = new HashSet<>();
                cu.findAll(ClassOrInterfaceDeclaration.class).forEach(t -> declarations.add(qualify(pkg,t.getNameAsString())));
                cu.findAll(EnumDeclaration.class).forEach(t -> declarations.add(qualify(pkg,t.getNameAsString())));
                cu.findAll(RecordDeclaration.class).forEach(t -> declarations.add(qualify(pkg,t.getNameAsString())));
                Set<String> refs = new HashSet<>();
                cu.getImports().forEach(i -> { if (!i.isAsterisk() && !i.isStatic()) refs.add(i.getNameAsString()); });
                cu.findAll(ClassOrInterfaceType.class).forEach(t -> refs.add(t.getNameWithScope()));
                cu.findAll(NameExpr.class).forEach(n -> refs.add(n.getNameAsString()));
                Path rel = base.relativize(file);
                String relString = rel.toString().replace('\\','/');
                boolean test = relString.contains("/test/") || relString.startsWith("test/") || relString.contains("Test") || relString.contains("Tests");
                sources.add(new Source(rel,pkg,declarations,refs,test));
            }
        }
        Map<String, Source> owners = new HashMap<>();
        for (Source s : sources) for (String d : s.declarations) owners.put(d,s);
        Map<Source, Set<Source>> dependents = new HashMap<>();
        for (Source candidate : sources) {
            for (String ref : candidate.references) {
                Source owner = owners.get(ref);
                if (owner == null && !ref.contains(".")) owner = owners.get(qualify(candidate.packageName,ref));
                if (owner != null && owner != candidate) dependents.computeIfAbsent(owner,k->new HashSet<>()).add(candidate);
            }
        }
        Set<Path> changedAbs = new HashSet<>();
        for (Path p : changed) changedAbs.add((p.isAbsolute()?p:base.resolve(p)).toAbsolutePath().normalize());
        Map<Source,Integer> distances = new HashMap<>(); Map<Source,List<String>> paths = new HashMap<>();
        ArrayDeque<Source> queue = new ArrayDeque<>();
        for (Source s : sources) if (changedAbs.contains(base.resolve(s.path).normalize())) { distances.put(s,0); paths.put(s,List.of(s.path.toString().replace('\\','/'))); queue.add(s); }
        while (!queue.isEmpty()) {
            Source current=queue.remove();
            for(Source next: dependents.getOrDefault(current,Set.of())) if(!distances.containsKey(next)) {
                distances.put(next,distances.get(current)+1);
                List<String> path=new ArrayList<>(paths.get(current)); path.add(next.path.toString().replace('\\','/')); paths.put(next,path); queue.add(next);
            }
        }
        List<Impact> result=new ArrayList<>();
        for(var e:distances.entrySet()) if(e.getValue()>0) {
            Source s=e.getKey(); result.add(new Impact(s.path.toString().replace('\\','/'),e.getValue(),e.getValue()==1?"high":"medium",paths.get(s),s.test?"Test source references a changed source type":"Source-level type/name reference path"));
        }
        result.sort(Comparator.comparingInt(Impact::distance).thenComparing(Impact::file));
        return result;
    }
    private static String qualify(String pkg,String name){return pkg.isEmpty()?name:pkg+"."+name;}
}
