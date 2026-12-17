import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Groups identical registration components without sharing authorization verdicts. */
public final class LicenseRecoverReadOnlyModuleGrouping {
    private LicenseRecoverReadOnlyModuleGrouping() { }

    /**
     * A group key is only a current, stable component observation. It is not an
     * original/Patch fingerprint, license state, or proof about another site.
     */
    public static String key(LicenseRecoverReadOnlyInspection.Result result) {
        if (result == null || !result.artifactObservationStable || result.state.isScanError()) return null;
        if ("JAVA".equals(result.runtime)) return javaKey(result);
        if ("DOTNET".equals(result.runtime)) return dotNetKey(result);
        return null;
    }

    /** Count only stable, recognized groups; the returned map cannot change a scan result. */
    public static Map<String,Integer> counts(Collection<LicenseRecoverReadOnlyInspection.Result> results) {
        Map<String,Integer> counts=new LinkedHashMap<String,Integer>();
        if (results != null) for (LicenseRecoverReadOnlyInspection.Result result:results) {
            String key=key(result);
            if (key != null) counts.put(key,counts.containsKey(key)?counts.get(key)+1:1);
        }
        return Collections.unmodifiableMap(counts);
    }

    private static String javaKey(LicenseRecoverReadOnlyInspection.Result result) {
        String hash=null;
        String selectedPath=null;
        int matches=0;
        for (LicenseRecoverReadOnlyInspection.Artifact artifact:result.artifacts) {
            String path=artifact.path;
            if (path==null || !path.matches("(?i)(?:WEB-INF/){1,2}lib/ITMCReg[^/]*\\.jar")) continue;
            if (!sha256(artifact.sha256)) return null;
            hash=artifact.sha256.toLowerCase(Locale.ROOT);
            selectedPath=path;
            matches++;
        }
        // The Java component observer also rules out a differently named JAR
        // that contains another RegisterMain, then double-checks the receipt.
        if (matches!=1 || result.codeEvidence==null || result.codeEvidence.componentHashes.size()!=1
                || !hash.equals(result.codeEvidence.componentHashes.get(selectedPath))) return null;
        return "JAVA:"+hash;
    }

    private static String dotNetKey(LicenseRecoverReadOnlyInspection.Result result) {
        String upper=null,lower=null;
        for (LicenseRecoverReadOnlyInspection.Artifact artifact:result.artifacts) {
            if ("bin/ITMC.Regedit.dll".equals(artifact.path)) {
                if (upper!=null || !sha256(artifact.sha256)) return null;
                upper=artifact.sha256.toLowerCase(Locale.ROOT);
            } else if ("bin/itmcRegedit.dll".equals(artifact.path)) {
                if (lower!=null || !sha256(artifact.sha256)) return null;
                lower=artifact.sha256.toLowerCase(Locale.ROOT);
            }
        }
        return upper==null && lower==null?null:"DOTNET:upper="+(upper==null?"-":upper)+";lower="+(lower==null?"-":lower);
    }

    static String[] comparisons(LicenseRecoverReadOnlyInspection.Result result) {
        String exact=key(result);
        if(exact==null)return null;
        String[] keys={exact,null,null,null};
        String marker="; class-set=";
        for(LicenseRecoverReadOnlyInspection.Artifact a:result.artifacts) {
            if("JAVA".equals(result.runtime) && result.codeEvidence.componentHashes.containsKey(a.path)) {
                int index=a.format.indexOf(marker);
                if(index>=0)keys[1]=a.format.substring(index+marker.length());
            } else if("DOTNET".equals(result.runtime)) {
                if("bin/ITMC.Regedit.dll".equals(a.path))keys[2]=a.sha256.toLowerCase(Locale.ROOT);
                if("bin/itmcRegedit.dll".equals(a.path))keys[3]=a.sha256.toLowerCase(Locale.ROOT);
            }
        }
        return keys;
    }

    static final class Peers {
        private final Map<String,java.util.List<Integer>> groups=new LinkedHashMap<>();
        private final java.util.List<String[]> rows=new java.util.ArrayList<>();
        private final java.util.List<String> names=new java.util.ArrayList<>();
        private static final String[] LABELS={"同模块","类相同","主库相同","兼容库相同"};
        private static final String[] DETAILS={"注册模块相同","JAR 不同，全部类相同","仅 ITMC.Regedit.dll 相同","仅 itmcRegedit.dll 相同"};
        void add(String name,String[] keys) {
            int row=rows.size();
            rows.add(keys);
            names.add(name);
            if(keys!=null)for(int i=0;i<keys.length;i++)if(keys[i]!=null)
                groups.computeIfAbsent(i+":"+keys[i],k->new java.util.ArrayList<>()).add(row);
        }
        String describe(int row,boolean detailed) {
            String[] keys=rows.get(row);
            if(keys==null)return "无法比对";
            java.util.List<String> parts=new java.util.ArrayList<>();
            for(int i=0;i<keys.length;i++) {
                if(keys[i]==null)continue;
                java.util.List<Integer> peers=groups.get(i+":"+keys[i]);
                int count=peers.size()-(i==0?1:groups.get("0:"+keys[0]).size());
                if(count<=0)continue;
                if(!detailed)parts.add(LABELS[i]+" "+count+" 站");
                else {
                    java.util.List<String> matches=new java.util.ArrayList<>();
                    for(int peer:peers) {
                        if(peer==row || (i!=0 && keys[0].equals(rows.get(peer)[0])))continue;
                        matches.add(names.get(peer));
                    }
                    parts.add(DETAILS[i]+"："+String.join("、",matches));
                }
            }
            return parts.isEmpty()?"未找到同组站点":String.join("；",parts);
        }
    }

    private static boolean sha256(String hash) { return hash!=null && hash.matches("(?i)[0-9a-f]{64}"); }
}
