import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;

/** Synthetic component receipts only; no vendor binaries or authorization writes. */
public final class LicenseRecoverReadOnlyModuleGroupingTest {
    private static int checks;
    private static void check(boolean okay,String why) {
        if(!okay)throw new AssertionError(why);
        checks++;
    }
    private static String hash(char digit) {
        char[] chars=new char[64];Arrays.fill(chars,digit);return new String(chars);
    }
    private static LicenseRecoverReadOnlyInspection.Artifact artifact(String path,String sha256) {
        return new LicenseRecoverReadOnlyInspection.Artifact(path,sha256,"synthetic",1);
    }
    private static LicenseRecoverReadOnlyInspection.Result result(String name,String runtime,boolean stable,
            LicenseRecoverLicenseState state,LicenseRecoverReadOnlyInspection.Artifact... artifacts) {
        LicenseRecoverReadOnlyCodeEvidence code=LicenseRecoverReadOnlyCodeEvidence.unassessed("synthetic");
        if ("JAVA".equals(runtime)) {
            LicenseRecoverReadOnlyInspection.Artifact selected=null;
            for (LicenseRecoverReadOnlyInspection.Artifact artifact:artifacts) {
                if (!artifact.path.matches("(?i)(?:WEB-INF/){1,2}lib/ITMCReg[^/]*\\.jar")) continue;
                if (selected!=null) { selected=null; break; }
                selected=artifact;
            }
            if (selected!=null && selected.sha256.matches("[0-9a-f]{64}"))
                code=code.bindComponents(Collections.singletonMap(selected.path,selected.sha256));
        }
        return resultWithEvidence(name,runtime,stable,state,code,artifacts);
    }
    private static LicenseRecoverReadOnlyInspection.Result resultWithEvidence(String name,String runtime,boolean stable,
            LicenseRecoverLicenseState state,LicenseRecoverReadOnlyCodeEvidence code,
            LicenseRecoverReadOnlyInspection.Artifact... artifacts) {
        return new LicenseRecoverReadOnlyInspection.Result(new File(name),"MODE",runtime,state,
                Arrays.asList(artifacts),"synthetic observation",null,
                code,"synthetic code","synthetic acceptance",
                LicenseRecoverReadOnlyDotNetCatalog.ModeRelations.unassessed(),stable);
    }
    public static void main(String[] args) {
        LicenseRecoverLicenseState unknown=LicenseRecoverLicenseState.unverified("synthetic unknown");
        LicenseRecoverReadOnlyInspection.Result javaA=result("java-a","JAVA",true,unknown,
                artifact("WEB-INF/lib/ITMCReg.jar",hash('a')),
                artifact("WEB-INF/classes/Gate.class",hash('b')));
        LicenseRecoverReadOnlyInspection.Result javaB=result("java-b","JAVA",true,unknown,
                artifact("WEB-INF/WEB-INF/lib/ITMCReg-v2.jar",hash('a')),
                artifact("WEB-INF/classes/Gate.class",hash('c')));
        String javaKey=LicenseRecoverReadOnlyModuleGrouping.key(javaA);
        check(javaKey!=null&&javaKey.equals(LicenseRecoverReadOnlyModuleGrouping.key(javaB)),
                "same Java registration bytes group across distinct site layouts and classes");
        check(unknown==javaA.state&&unknown==javaB.state
                &&unknown.codeIntegrity==LicenseRecoverLicenseState.CodeIntegrity.UNKNOWN,
                "grouping does not promote activation or Patch status");

        LicenseRecoverReadOnlyInspection.Result javaOther=result("java-c","JAVA",true,unknown,
                artifact("WEB-INF/lib/ITMCReg.jar",hash('d')));
        check(!javaKey.equals(LicenseRecoverReadOnlyModuleGrouping.key(javaOther)),
                "different registration bytes remain in separate groups");
        check(LicenseRecoverReadOnlyModuleGrouping.key(resultWithEvidence("java-shadowed","JAVA",true,
                unknown,LicenseRecoverReadOnlyCodeEvidence.unassessed("second RegisterMain in another JAR"),
                artifact("WEB-INF/lib/ITMCReg.jar",hash('a'))))==null,
                "a second registration entry under another JAR name revokes grouping");
        check(LicenseRecoverReadOnlyModuleGrouping.key(result("java-multiple","JAVA",true,unknown,
                artifact("WEB-INF/lib/ITMCReg.jar",hash('a')),
                artifact("WEB-INF/lib/ITMCReg-copy.jar",hash('a'))))==null,
                "ambiguous multiple registration JARs cannot be grouped");
        check(LicenseRecoverReadOnlyModuleGrouping.key(result("java-bad","JAVA",true,unknown,
                artifact("WEB-INF/lib/ITMCReg.jar","not-a-hash")))==null,
                "malformed artifact receipts cannot be grouped");
        check(LicenseRecoverReadOnlyModuleGrouping.key(result("java-unstable","JAVA",false,unknown,
                artifact("WEB-INF/lib/ITMCReg.jar",hash('a'))))==null,
                "revoked artifact observations cannot leak a stale group key");
        check(LicenseRecoverReadOnlyModuleGrouping.key(result("java-error","JAVA",true,
                LicenseRecoverLicenseState.scanError("synthetic read error"),
                artifact("WEB-INF/lib/ITMCReg.jar",hash('a'))))==null,
                "scan errors cannot be grouped even with synthetic stable receipts");

        LicenseRecoverReadOnlyInspection.Result dotNetA=result("net-a","DOTNET",true,unknown,
                artifact("bin/ITMC.Regedit.dll",hash('1')),
                artifact("bin/itmcRegedit.dll",hash('2')),
                artifact("bin/ITMC.Web.dll",hash('3')));
        LicenseRecoverReadOnlyInspection.Result dotNetB=result("net-b","DOTNET",true,unknown,
                artifact("bin/ITMC.Web.dll",hash('4')),
                artifact("bin/itmcRegedit.dll",hash('2')),
                artifact("bin/ITMC.Regedit.dll",hash('1')));
        LicenseRecoverReadOnlyModuleGrouping.Peers peers=new LicenseRecoverReadOnlyModuleGrouping.Peers();
        peers.add("A",LicenseRecoverReadOnlyModuleGrouping.comparisons(dotNetA));
        peers.add("B",LicenseRecoverReadOnlyModuleGrouping.comparisons(dotNetB));
        peers.add("C",LicenseRecoverReadOnlyModuleGrouping.comparisons(result("C","DOTNET",true,unknown,
                artifact("bin/ITMC.Regedit.dll",hash('1')),artifact("bin/itmcRegedit.dll",hash('5')))));
        peers.add("D",LicenseRecoverReadOnlyModuleGrouping.comparisons(result("D","DOTNET",true,unknown,
                artifact("bin/ITMC.Regedit.dll",hash('6')),artifact("bin/itmcRegedit.dll",hash('5')))));
        check(peers.describe(0,false).equals("同模块 1 站；主库相同 1 站") && !peers.describe(0,true).contains("：D"),
                "partial DLL matches exclude exact peers and do not propagate");
        check(peers.describe(2,true).contains("itmcRegedit.dll 相同：D"), "compatibility DLL is independent");
        String dotNetKey=LicenseRecoverReadOnlyModuleGrouping.key(dotNetA);
        check(dotNetKey!=null&&dotNetKey.equals(LicenseRecoverReadOnlyModuleGrouping.key(dotNetB)),
                "complete case-distinct DLL tuple groups independently of web DLL and ordering");
        check(!dotNetKey.equals(LicenseRecoverReadOnlyModuleGrouping.key(result("net-upper-only","DOTNET",true,unknown,
                artifact("bin/ITMC.Regedit.dll",hash('1'))))),
                "missing lower registration DLL changes the tuple");
        check(!dotNetKey.equals(LicenseRecoverReadOnlyModuleGrouping.key(result("net-lower-changed","DOTNET",true,unknown,
                artifact("bin/ITMC.Regedit.dll",hash('1')),
                artifact("bin/itmcRegedit.dll",hash('5'))))),
                "one changed DLL separates dual-component builds");
        check(LicenseRecoverReadOnlyModuleGrouping.key(result("net-web-only","DOTNET",true,unknown,
                artifact("bin/ITMC.Web.dll",hash('3'))))==null,
                "web DLL alone is not a registration module");

        Map<String,Integer> counts=LicenseRecoverReadOnlyModuleGrouping.counts(Arrays.asList(javaA,javaB,
                javaOther,dotNetA,dotNetB));
        check(counts.get(javaKey)==2&&counts.get(dotNetKey)==2&&counts.size()==3,
                "batch counts use only equal stable module keys");
        check(LicenseRecoverReadOnlyModuleGrouping.counts(Collections.singletonList(result("unstable","JAVA",false,
                unknown,artifact("WEB-INF/lib/ITMCReg.jar",hash('a'))))).isEmpty(),
                "unstable scan does not enter batch counts");
        try {counts.clear();throw new AssertionError("mutable group counts");}
        catch(UnsupportedOperationException expected){checks++;}
        String json=javaA.toJson(counts.get(javaKey));
        check(json.contains("\"registrationModuleKey\":\""+javaKey+"\"")
                &&json.contains("\"sharedModuleCount\":2")
                &&json.contains("\"artifactObservationStable\":true")
                &&json.contains("\"codeIntegrity\":\"UNKNOWN\""),
                "CLI JSON reports grouping separately from code integrity");
        String revoked=result("revoked","JAVA",false,unknown,
                artifact("WEB-INF/lib/ITMCReg.jar",hash('a'))).toJson(9);
        check(revoked.contains("\"registrationModuleKey\":\"\"")
                &&revoked.contains("\"sharedModuleCount\":0")
                &&revoked.contains("\"artifactObservationStable\":false"),
                "CLI JSON keeps revoked observations ungrouped");
        try {
            String original=jarFingerprint(false,1), repacked=jarFingerprint(true,1);
            check(original.contains("class-set=") && original.equals(repacked),
                    "entry order and resource changes do not alter class fingerprints");
            check(!original.equals(jarFingerprint(false,2)), "same header and length cannot conceal changed class bytes");
        } catch(Exception e) { throw new AssertionError(e); }
        System.out.println("PASS: read-only shared registration-module grouping ("+checks+" checks)");
    }

    private static String jarFingerprint(boolean reverse,int value) throws Exception {
        java.nio.file.Path file=java.nio.file.Files.createTempFile("module-test-", ".jar");
        try {
            try(java.util.jar.JarOutputStream out=new java.util.jar.JarOutputStream(java.nio.file.Files.newOutputStream(file))) {
                String[] names={"itmc/regedit/RegisterMain.class","Other.class","info.txt"};
                for(int i=0;i<names.length;i++) {
                    String name=names[reverse?2-i:i];
                    out.putNextEntry(new java.util.jar.JarEntry(name));
                    if(name.endsWith(".class"))out.write(new byte[]{-54,-2,-70,-66,0,0,0,52,(byte)value});
                    else out.write(reverse?1:0);
                    out.closeEntry();
                }
            }
            return LicenseRecoverReadOnlyInspection.jarFormat(file);
        } finally { java.nio.file.Files.deleteIfExists(file); }
    }
}
