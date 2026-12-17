package dev.impact;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AnalyzerTest {
    @TempDir Path dir;
    @Test void findsTransitiveProductionAndTestImpact() throws Exception {
        write("src/main/java/app/Model.java","package app; public class Model {}");
        write("src/main/java/app/Service.java","package app; public class Service { Model model; }");
        write("src/test/java/app/ServiceTest.java","package app; class ServiceTest { Service service; }");
        var impacts=new Analyzer().analyze(dir,List.of(Path.of("src/main/java/app/Model.java")));
        assertEquals(List.of("src/main/java/app/Service.java","src/test/java/app/ServiceTest.java"),impacts.stream().map(Analyzer.Impact::file).toList());
        assertEquals(2,impacts.get(1).distance());
        assertEquals("high",impacts.get(0).confidence());
    }
    @Test void unrelatedSourceNotReported() throws Exception {
        write("A.java","class A {}"); write("B.java","class B {}");
        assertTrue(new Analyzer().analyze(dir,List.of(Path.of("A.java"))).isEmpty());
    }
    private void write(String name,String text)throws Exception{Path p=dir.resolve(name);Files.createDirectories(p.getParent());Files.writeString(p,text);}
}
