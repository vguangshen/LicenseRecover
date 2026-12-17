import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Comparator;

/** Synthetic receipts and a synthetic local result; never loads a vendor class or real license. */
public final class LicenseRecoverReadOnlyJavaAlternateVerifierTest {
    private static int checks;
    private static void check(boolean ok,String why){checks++;if(!ok)throw new AssertionError(why);}
    private static void put(Path root,String path,String text)throws Exception {
        Path p=root.resolve(path);Files.createDirectories(p.getParent());Files.write(p,text.getBytes(StandardCharsets.UTF_8));
    }
    private static LicenseRecoverReadOnlyJavaAlternateVerifier.Profile profile(Path root,
            LicenseRecoverReadOnlyJavaAlternateVerifier.Layout layout)throws Exception {
        return LicenseRecoverReadOnlyJavaAlternateVerifier.snapshot(root,
                layout==LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YX305_CLASSES_LOCAL_ENTRY,
                layout==LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YT_CLOUD_PRIOR_LOCAL_ENTRY)
                .fixture("synthetic-alternate-entry","Gate.class",layout);
    }
    private static LicenseRecoverLicenseState inspect(Path root,LicenseRecoverReadOnlyJavaAlternateVerifier.Profile profile,
            LicenseRecoverReadOnlyJavaAlternateVerifier.LocalEvaluator engine,Runnable hook) {
        return LicenseRecoverReadOnlyJavaAlternateVerifier.verifyReviewed(root.toFile(),
                new LicenseRecoverReadOnlyJavaAlternateVerifier.Profile[]{profile},engine,1L,
                new LicenseRecoverReadOnlyJavaMachineIdentity.Identity(true,"synthetic-machine","synthetic","synthetic identity"),hook);
    }
    private static LicenseRecoverReadOnlyJavaAlternateVerifier.Check local(boolean core,boolean scope) {
        return new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(scope?LicenseRecoverLicenseState.LocalCondition.SATISFIED
                :LicenseRecoverLicenseState.LocalCondition.PRODUCT_MISMATCH,"synthetic local facts",core,scope,true,false);
    }
    private static void yx305Entry(Path parent)throws Exception {
        Path root=parent.resolve("yx305-source-entry");
        Path gate=root.resolve("WEB-INF/classes/Gate.class");
        Files.createDirectories(gate.getParent());
        Files.write(gate,new byte[]{(byte)0xca,(byte)0xfe,(byte)0xba,(byte)0xbe,0,0,0,52});
        put(root,"WEB-INF/lib/support.jar","synthetic-code-receipt");
        put(root,"WEB-INF/classes/config.xml","<root><SystemSoft><SoftVersionID>YX-PRODUCT</SoftVersionID>"
                +"<regInfo>MODE-A,MODE-B</regInfo></SystemSoft><reg><regType>1</regType>"
                +"<regName>PRIVATE_RECORD</regName></reg></root>");
        put(root,"systemConfig.yml","global.system.VersionID=YX-PRODUCT\n");
        put(root,"WEB-INF/classes/similarityindex/_0.fdt","synthetic index data");
        put(root,"WEB-INF/classes/sqlite/rows.db","synthetic business data");
        put(root,"WEB-INF/classes/newsindex/_0.cfs","synthetic news index");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile reviewed=profile(root,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YX305_CLASSES_LOCAL_ENTRY);
        LicenseRecoverReadOnlyJavaAlternateVerifier.LocalEvaluator engine=(bytes,product,mode,machine,now)->{
            check("YX-PRODUCT".equals(product),"YX305 constructs the first classpath product");
            return local(true,"MODE-B".equals(mode));
        };
        LicenseRecoverLicenseState accepted=inspect(root,reviewed,engine,null);
        check(accepted.acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE
                &&accepted.localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED,
                "YX305 classpath registration record and configured scope accept");
        check(!accepted.evidence.contains("PRIVATE_RECORD"),"YX305 evidence redacts registration payload");
        check(inspect(root,reviewed,engine,()->{
            try{put(root,"WEB-INF/classes/config.xml","<root><reg><regType>2</regType>"
                    +"<regName>CHANGED_DURING_READ</regName></reg></root>");}
            catch(Exception e){throw new RuntimeException(e);}
        }).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "YX305 classpath record change between receipts revokes acceptance");
        put(root,"WEB-INF/classes/config.xml","<root><SystemSoft><SoftVersionID>YX-PRODUCT</SoftVersionID>"
                +"<regInfo>MODE-A,MODE-B</regInfo></SystemSoft><reg><regType>1</regType>"
                +"<regName>PRIVATE_RECORD</regName></reg></root>");
        put(root,"WEB-INF/classes/sqlite/rows.db","changed generated business data");
        check(inspect(root,reviewed,engine,null).acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,
                "reviewed business data has no effect on the activation entry");
        put(root,"WEB-INF/classes/sqlite/entry.properties","new bootstrap-like resource");
        check(inspect(root,reviewed,engine,null).acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                "a new config-like resource in a business folder still invalidates the review");
        Files.delete(root.resolve("WEB-INF/classes/sqlite/entry.properties"));
        put(root,"WEB-INF/classes/config.xml","<root><SystemSoft><SoftVersionID>YX-PRODUCT</SoftVersionID>"
                +"<regInfo>MODE-A,MODE-B</regInfo></SystemSoft><reg><regType>2</regType>"
                +"<regName>PRIVATE_RECORD</regName></reg></root>");
        check(inspect(root,reviewed,engine,null).acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                "network-first registration mode cannot borrow local acceptance");
        Files.delete(root.resolve("WEB-INF/classes/config.xml"));
        put(root,"config.xml","<root><reg><regType>1</regType><regName>WRONG_ROOT</regName></reg></root>");
        check(inspect(root,reviewed,engine,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NO_RECORD,
                "root registration record cannot replace YX305 classpath record");
    }
    private static void ptEntry(Path root)throws Exception {
        put(root,"config.xml","<root><reg><regType>1</regType><regName>PRIVATE_RECORD</regName></reg></root>");
        put(root,"data/config.xml","<root><SystemSoft><SoftVersionID>PT-PRODUCT</SoftVersionID></SystemSoft><System id='PT-MODE'/></root>");
        put(root,"WEB-INF/classes/config.xml","<root><SystemSoft><SoftVersionID>WRONG-CLASSES-PRODUCT</SoftVersionID></SystemSoft></root>");
        put(root,"systemConfig.yml","global.system.VersionID=PT-MODE\n");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile pt=profile(root,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.PT_LOCAL_ENTRY);
        LicenseRecoverReadOnlyJavaAlternateVerifier.LocalEvaluator engine=(a,product,mode,d,e)->{
            check("PT-PRODUCT".equals(product)&&"PT-MODE".equals(mode),
                    "PT constructor reads data/SoftVersionID and product scope reads root VersionID");
            return local(true,true);
        };
        LicenseRecoverLicenseState accepted=inspect(root,pt,engine,null);
        check(accepted.acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,
                "reviewed PT local-first registration/product branch accepts complete positive facts");
        check(!accepted.evidence.contains("PRIVATE_RECORD"),"PT result does not disclose registration payload");
        put(root,"data/config.xml","<root><SystemSoft><SoftVersionID>CHANGED-PRODUCT</SoftVersionID></SystemSoft></root>");
        check(inspect(root,pt,(a,b,c,d,e)->local(true,false),null).acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                "a changed PT product cannot borrow the original record's scope");
        put(root,"data/config.xml","<root><SystemSoft><SoftVersionID>PT-PRODUCT</SoftVersionID><SoftVersionID>AMBIGUOUS</SoftVersionID></SystemSoft></root>");
        check(inspect(root,pt,engine,null).acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                "duplicate PT constructor product cannot create a positive result");
        put(root,"data/config.xml","<root><SystemSoft><SoftVersionID>PT-PRODUCT</SoftVersionID></SystemSoft><System id='PT-MODE'/></root>");
        check(inspect(root,pt,engine,()->{try{put(root,"systemConfig.yml","global.system.VersionID=OTHER\n");}
                catch(Exception e){throw new RuntimeException(e);}})
                .localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "changing PT mode between the two receipts revokes the positive result");
        put(root,"systemConfig.yml","global.system.VersionID=PT-MODE\n");
        Files.delete(root.resolve("config.xml"));
        check(inspect(root,pt,engine,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NO_RECORD,
                "PT data/config.xml cannot substitute for missing root registration record");
    }
    private static void ytCloudCandidate(Path root)throws Exception {
        put(root,"config.xml","<root><reg><regType>1</regType><regName>PRIVATE_RECORD</regName></reg></root>");
        put(root,"systemConfig.yml","global.system.VersionID=YT-MODE\n");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile yt=profile(root,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YT_CLOUD_PRIOR_LOCAL_ENTRY);
        LicenseRecoverReadOnlyJavaAlternateVerifier.LocalEvaluator engine=(a,product,mode,d,time)->{
            check("YT001".equals(product)&&"YT-MODE".equals(mode)&&time==2L,
                    "YT generic candidate uses the source-fixed product, configured mode and strict app date");
            return local(true,true);
        };
        LicenseRecoverLicenseState local=inspect(root,yt,engine,null);
        check(local.localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED
                &&local.acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                "a successful YT generic primitive cannot bypass an earlier dynamic cloud mapping");
        check(local.evidence.contains("云端产品映射")&&!local.evidence.contains("PRIVATE_RECORD"),
                "pending YT result explains the earlier branch without exposing the record");
        check(local.evidence.contains("缓存缺失"),"YT cloud candidate reports an absent local fallback cache");
        put(root,"data/registerProduct.txt","PRIVATE_CACHE_RECORD");
        check(inspect(root,yt,engine,null).evidence.contains("缓存存在"),
                "YT cloud candidate reports an existing fallback cache without decoding or promoting it");
        check(inspect(root,yt,engine,()->{
            try{put(root,"data/registerProduct.txt","CHANGED_CACHE_RECORD");}
            catch(Exception e){throw new RuntimeException(e);}
        }).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "YT cloud fallback cache mutation during the double read revokes the observation");
        Files.delete(root.resolve("data/registerProduct.txt"));
        put(root,"config.xml","<root><reg><regType>2</regType><regName>PRIVATE_RECORD</regName></reg></root>");
        check(inspect(root,yt,(a,b,c,d,e)->{throw new AssertionError("wrong mode reached local primitive");},null)
                .localCondition==LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,
                "YT network-first mode does not borrow a local candidate pass");
        put(root,"config.xml","<root><reg><regType>1</regType><regName>PRIVATE_RECORD</regName></reg></root>");
        check(inspect(root,yt,engine,()->{try{put(root,"systemConfig.yml","global.system.VersionID=OTHER\n");}
                catch(Exception e){throw new RuntimeException(e);}})
                .localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "YT cloud candidate still requires matching before/after input receipts");
    }
    private static void configuredEntries(Path root)throws Exception {
        put(root,"systemConfig.yml","global.system.VersionID=MODE\n");
        put(root,"WEB-INF/lib/config.xml","<root><reg><regType>1</regType><regName>PRIVATE_RECORD</regName></reg></root>");
        put(root,"WEB-INF/classes/config.xml","<root><SystemSoft><SoftVersionID>FIRST</SoftVersionID><FinalProduct>LAST</FinalProduct></SystemSoft></root>");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile library=profile(root,LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.LIBRARY_LOCAL_ENTRY);
        LicenseRecoverLicenseState lib=inspect(root,library,(a,product,mode,d,e)->{
            check("LAST".equals(product)&&"MODE".equals(mode),"legacy product is the last direct SystemSoft child, not a guessed field");
            return local(true,true);
        },null);
        check(lib.localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED
                &&lib.acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,"complete local facts prove the reviewed library registration/product gate");
        check(lib.authorization==LicenseRecoverLicenseState.Authorization.UNVERIFIED
                &&lib.codeIntegrity==LicenseRecoverLicenseState.CodeIntegrity.UNKNOWN,"local facts cannot become native activation or Patch provenance");
        check(!lib.evidence.contains("PRIVATE_RECORD")&&!lib.evidence.contains("synthetic-machine"),"configured entry paths redact real values");
        check(!root.getFileName().toString().contains("QT100101")&&lib.localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED,
                "an unrelated directory name receives the content-bound result");
        put(root,"WEB-INF/classes/config.xml.preoneclick.bak","sealed backup A");
        check(inspect(root,library,null,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "a newly added config backup is still a changed sealed startup resource");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile backup=profile(root,LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.LIBRARY_LOCAL_ENTRY);
        put(root,"WEB-INF/classes/config.xml.preoneclick.bak","sealed backup B");
        check(inspect(root,backup,null,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "a same-name changed backup cannot inherit an audited resource variant");
        Files.delete(root.resolve("WEB-INF/classes/config.xml.preoneclick.bak"));
        put(root,"data/config.xml","<root><SystemSoft><SoftVersionID>P1,P2</SoftVersionID><regInfo>A,B</regInfo></SystemSoft></root>");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile qt=profile(root,LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.QT30_LOCAL_ENTRY);
        final int[] laterProducts={0};
        LicenseRecoverLicenseState firstCore=inspect(root,qt,(a,product,mode,d,e)->{
            if("P2".equals(product))laterProducts[0]++;
            return local(true,"P2".equals(product));
        },null);
        check(laterProducts[0]==0&&firstCore.localCondition==LicenseRecoverLicenseState.LocalCondition.PRODUCT_MISMATCH,
                "scope failure after the first constructor's core success cannot jump to a later constructor");
        check(inspect(root,qt,(a,product,b,c,d)->"P1".equals(product)
                ?new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,"requires finite write",false,false,true,true)
                :local(true,true),null).localCondition==LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,
                "an unresolved finite-write candidate cannot be replaced by a later candidate's pass");
        check(inspect(root,qt,(a,product,b,c,d)->"P1".equals(product)
                ?new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(LicenseRecoverLicenseState.LocalCondition.MACHINE_MISMATCH,"first local mismatch; other fallbacks unknown",false,false,true,false)
                :local(true,true),null).localCondition==LicenseRecoverLicenseState.LocalCondition.MACHINE_MISMATCH,
                "local mismatch cannot prove the earlier constructor's network/HASP failed and select a later candidate");
        LicenseRecoverLicenseState qtScope=inspect(root,qt,(a,product,mode,d,e)->{
            check("P1".equals(product),"QT constructor comes from data SoftVersionID, not classes metadata or the directory");
            return local(true,"B".equals(mode));
        },null);
        check(qtScope.localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED
                &&qtScope.acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,"QT accepts its first core-valid constructor and any configured product scope");
        put(root,"WEB-INF/classes/config.xml","<root><SystemSoft><SoftVersionID>XMT-PRODUCT</SoftVersionID><regInfo>ALTERNATE-MODE</regInfo></SystemSoft></root>");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile xmt=profile(root,LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.XMT_LOCAL_ENTRY);
        LicenseRecoverLicenseState alternate=inspect(root,xmt,(a,product,mode,d,e)->{
            check("XMT-PRODUCT".equals(product),"XMT uses classes SoftVersionID despite conflicting data metadata");
            return local(true,"ALTERNATE-MODE".equals(mode));
        },null);
        check(alternate.localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED,"XMT alternative scope can pass while its display mode is absent");
        check(inspect(root,xmt,(a,b,c,d,e)->new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(
                LicenseRecoverLicenseState.LocalCondition.IDENTITY_UNAVAILABLE,"identity unavailable",false,false,true,false),null)
                .localCondition==LicenseRecoverLicenseState.LocalCondition.IDENTITY_UNAVAILABLE,"unknown identity is not converted to machine mismatch or acceptance");
        check(inspect(root,xmt,(a,b,c,d,e)->new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(
                LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,"requires quota write",false,false,true,true),null)
                .acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,"configured entry never consumes finite quota or promotes it");
        put(root,"WEB-INF/classes/config.xml","<root><SystemSoft><SoftVersionID>XMT0102</SoftVersionID><regInfo>QT100110,QT100106</regInfo></SystemSoft></root>");
        put(root,"systemConfig.yml","global.system.VersionID=XMT0102\n");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile xmtConcrete=profile(root,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.XMT_LOCAL_ENTRY);
        check(inspect(root,xmtConcrete,(a,product,mode,d,e)->{
            check("XMT0102".equals(product)&&"QT100110".equals(mode),
                    "XMT concrete runtime constructor and first declared scope come from startup metadata");
            return local(true,true);
        },null).acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,
                "XMT family label XMT01 cannot replace the actual XMT0102 constructor product");
        put(root,"systemConfig.yml","global.system.VersionID=YT00123\n");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile mapped=profile(root,LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YT_MAPPED_LOCAL_ENTRY);
        LicenseRecoverLicenseState mappedScope=inspect(root,mapped,(a,product,mode,d,time)->{
            check("QT1001".equals(product),"YT00123 uses its fixed mapped constructor before generic YT001 fallback");
            check(time==2L,"YT checks its stricter end instant after the observation time");
            return local(true,"QT100109".equals(mode));
        },null);
        check(mappedScope.localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED
                &&mappedScope.acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,"either mapped YT scope proves the reviewed registration/product gate");
        put(root,"systemConfig.yml","global.system.VersionID=YT00138\n");
        check(inspect(root,mapped,(a,b,c,d,e)->{throw new AssertionError("wrong mapped product must not be evaluated");},null)
                .localCondition==LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,"a changed dynamic mode cannot reuse YT00123's fixed mapping");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile generic=profile(root,LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YT_GENERIC_LOCAL_ENTRY);
        check(inspect(root,generic,(a,product,mode,d,e)->{
            check("YT001".equals(product)&&"YT00138".equals(mode),"YT generic fallback uses the code-derived product and configured mode");
            return local(true,true);
        },null).localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED,"YT generic local evidence does not depend on a hard-coded application directory");
        check(inspect(root,generic,(a,b,c,d,e)->local(true,true),()->{try{put(root,"systemConfig.yml","global.system.VersionID=CHANGED\n");}catch(Exception e){throw new RuntimeException(e);}})
                .localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,"changing current product configuration between reads revokes the earlier proof");
    }
    private static void configuredProofBoundaries(Path root)throws Exception {
        LicenseRecoverReadOnlyJavaAlternateVerifier.Layout[] layouts={
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.LIBRARY_LOCAL_ENTRY,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.QT30_LOCAL_ENTRY,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.PT_LOCAL_ENTRY,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.PT_LOCAL_ENTRY_STRICT,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.XMT_LOCAL_ENTRY,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YT_MAPPED_LOCAL_ENTRY,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YT_GENERIC_LOCAL_ENTRY};
        put(root,"WEB-INF/classes/config.xml","<root><SystemSoft><SoftVersionID>P1</SoftVersionID><regInfo>P1</regInfo></SystemSoft></root>");
        put(root,"data/config.xml","<root><SystemSoft><SoftVersionID>P1,P2</SoftVersionID><regInfo>A,B</regInfo></SystemSoft></root>");
        for(LicenseRecoverReadOnlyJavaAlternateVerifier.Layout layout:layouts) {
            if(layout==LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.PT_LOCAL_ENTRY
                    ||layout==LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.PT_LOCAL_ENTRY_STRICT)
                put(root,"data/config.xml","<root><SystemSoft><SoftVersionID>P1</SoftVersionID></SystemSoft></root>");
            String version=layout==LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YT_MAPPED_LOCAL_ENTRY?"YT00123"
                    :layout==LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YT_GENERIC_LOCAL_ENTRY?"YT00138":"MODE";
            put(root,"systemConfig.yml","global.system.VersionID="+version+"\n");
            String path=layout==LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.LIBRARY_LOCAL_ENTRY?"WEB-INF/lib/config.xml":"config.xml";
            put(root,path,"<root><reg><regType>1</regType><regName>PRIVATE_RECORD</regName></reg></root>");
            LicenseRecoverReadOnlyJavaAlternateVerifier.Profile current=profile(root,layout);
            LicenseRecoverLicenseState accepted=inspect(root,current,(a,b,c,d,e)->local(true,true),null);
            check(accepted.acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE
                    &&accepted.localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED,
                    "each configured gate accepts its independently proven local-first path");
            check(accepted.authorization==LicenseRecoverLicenseState.Authorization.UNVERIFIED
                    &&accepted.codeIntegrity==LicenseRecoverLicenseState.CodeIntegrity.UNKNOWN,
                    "configured acceptance remains separate from native validity and Patch provenance");
            if(layout==LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.PT_LOCAL_ENTRY_STRICT) {
                check(inspect(root,current,(a,b,c,d,time)->new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(
                        time<2L?LicenseRecoverLicenseState.LocalCondition.SATISFIED:LicenseRecoverLicenseState.LocalCondition.EXPIRED,
                        "strict PT expiry instant",time<2L,time<2L,true,false),null)
                        .acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                        "current PT strict expiry cannot inherit the library's inclusive date boundary");
            }
            for(String mode:new String[]{"2","3"}) {
                put(root,path,"<root><reg><regType>"+mode+"</regType><regName>PRIVATE_RECORD</regName></reg></root>");
                final int[] primitiveCalls={0};
                LicenseRecoverLicenseState pending=inspect(root,current,(a,b,c,d,e)->{
                    primitiveCalls[0]++;return local(true,true);
                },null);
                check(pending.acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED&&primitiveCalls[0]==0,
                        "HASP/network-first dispatch cannot borrow a later synthetic local pass");
            }
            put(root,path,"<root><reg><regType>1</regType><regName>PRIVATE_RECORD</regName></reg></root>");
            check(inspect(root,current,(a,b,c,d,e)->new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(
                    LicenseRecoverLicenseState.LocalCondition.SATISFIED,"finite quota requires write",true,true,true,true),null)
                    .acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                    "every configured layout rejects a successful primitive that requires quota consumption");
            check(inspect(root,current,(a,b,c,d,e)->new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(
                    LicenseRecoverLicenseState.LocalCondition.SATISFIED,"unselected local candidate",true,true,false,false),null)
                    .acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                    "a primitive cannot promote an unselected local path");
        }
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile generic=profile(root,LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.YT_GENERIC_LOCAL_ENTRY);
        put(root,"data/system.json","{\"@productId\":\"OTHER\",\"@productModuleId\":\"OTHER-MODE\"}");
        LicenseRecoverLicenseState earlierPaas=inspect(root,generic,(a,b,c,d,e)->local(true,true),null);
        check(earlierPaas.localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED
                &&earlierPaas.acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                "a present earlier PaaS source prevents promotion of the later generic YT local candidate");
        check(earlierPaas.evidence.contains("data/system.json")&&!earlierPaas.evidence.contains("OTHER-MODE"),
                "the pending reason identifies the missing dispatch proof without leaking PaaS values");
        Files.delete(root.resolve("data/system.json"));
        check(inspect(root,generic,(a,b,c,d,e)->local(true,true),()->{
            try{put(root,"data/system.json","{}");}catch(Exception e){throw new RuntimeException(e);}
        }).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "adding an earlier PaaS source between input receipts revokes the generic positive result");
        Files.delete(root.resolve("data/system.json"));
        check(inspect(root,generic,(a,b,c,d,time)->new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(
                time<2L?LicenseRecoverLicenseState.LocalCondition.SATISFIED:LicenseRecoverLicenseState.LocalCondition.EXPIRED,
                "strict application expiry instant",time<2L,time<2L,true,false),null)
                .acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                "YT's strict application expiry cannot inherit the library's inclusive date boundary");
    }
    private static void reviewedDs501Backups(Path parent,String name,String reviewId,
            String first,String second)throws Exception {
        Path site=parent.resolve(name+"-reviewed-backups");
        Path gate=site.resolve("WEB-INF/classes/Gate.class");
        Files.createDirectories(gate.getParent());
        Files.write(gate,new byte[]{(byte)0xca,(byte)0xfe,(byte)0xba,(byte)0xbe,0,0,0,52});
        put(site,"WEB-INF/lib/support.jar","synthetic-code-receipt");
        put(site,"WEB-INF/classes/config.xml",
                "<root><SystemSoft><SoftVersionID>PRODUCT</SoftVersionID></SystemSoft></root>");
        put(site,"systemConfig.yml","global.system.VersionID=MODE\n");
        put(site,"WEB-INF/lib/config.xml",
                "<root><reg><regType>1</regType><regName>PRIVATE_RECORD</regName></reg></root>");
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile baseline=profile(site,
                LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.LIBRARY_LOCAL_ENTRY);
        LicenseRecoverReadOnlyJavaAlternateVerifier.Profile reviewed=
                new LicenseRecoverReadOnlyJavaAlternateVerifier.Profile(reviewId,
                        baseline.anchor,baseline.anchorHash,baseline.classCount,baseline.classes,
                        baseline.libraryCount,baseline.libraries,baseline.wiring,
                        LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.LIBRARY_LOCAL_ENTRY);
        LicenseRecoverReadOnlyJavaAlternateVerifier.LocalEvaluator engine=(bytes,product,mode,machine,now)->{
            check("PRODUCT".equals(product)&&"MODE".equals(mode),
                    "reviewed "+name+" entry uses the active classes product and system mode");
            return local(true,true);
        };
        check(inspect(site,reviewed,engine,null).acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,
                "reviewed local branch accepts before backup copies are present");
        put(site,first,"old inert copy A");put(site,second,"old inert copy B");
        check(inspect(site,reviewed,engine,null).acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,
                "only the two exact "+name+" copies are excluded from its reviewed wiring digest");
        check(inspect(site,baseline,engine,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "another profile cannot inherit the "+name+" backup exception");
        String receipt=LicenseRecoverReadOnlyJavaAlternateVerifier.inputSnapshot(site.toFile());
        put(site,first,"old inert copy A changed");
        check(!receipt.equals(LicenseRecoverReadOnlyJavaAlternateVerifier.inputSnapshot(site.toFile())),
                "inert copies remain in the complete before/after input identity");
        check(inspect(site,reviewed,engine,()->{try{put(site,second,"changed during scan");}
                catch(Exception e){throw new RuntimeException(e);}})
                .localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "a backup change during the double-read revokes acceptance");
        put(site,"WEB-INF/classes/config.xml.20261209000000.preoneclick.bak","unexpected third copy");
        check(inspect(site,reviewed,engine,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "an additional timestamped copy remains sealed as a new resource");
        Files.delete(site.resolve("WEB-INF/classes/config.xml.20261209000000.preoneclick.bak"));
        put(site,"WEB-INF/classes/other.properties","new bootstrap input");
        check(inspect(site,reviewed,engine,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                "an unrelated added resource still invalidates the reviewed startup wiring");
    }
    public static void main(String[] args)throws Exception {
        Path root=Files.createTempDirectory("lr-alternate-synthetic-");
        try {
            Path classes=Files.createDirectories(root.resolve("WEB-INF/classes"));
            Files.createDirectories(root.resolve("WEB-INF/lib"));
            Files.write(classes.resolve("Gate.class"),new byte[]{(byte)0xca,(byte)0xfe,(byte)0xba,(byte)0xbe,0,0,0,52});
            put(root,"WEB-INF/lib/support.jar","synthetic-code-receipt");
            put(root,"WEB-INF/classes/application.properties","spring.datasource.password=PRIVATE_DB_SECRET\nspring.main.sources=fixture.Gate\n");
            LicenseRecoverReadOnlyJavaAlternateVerifier.Profile missing=profile(root,LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.DEFAULT_LIBRARY);
            put(root,"WEB-INF/classes/build-marker.txt","synthetic second build with the same entry class");
            LicenseRecoverReadOnlyJavaAlternateVerifier.Profile second=profile(root,LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.DEFAULT_LIBRARY);
            check(LicenseRecoverReadOnlyJavaAlternateVerifier.verifyAnchored(root.toFile(),
                    new LicenseRecoverReadOnlyJavaAlternateVerifier.Profile[]{missing,second})
                    .localCondition==LicenseRecoverLicenseState.LocalCondition.NO_RECORD,
                    "a first anchor match with a different full build cannot hide a later reviewed build");
            Files.delete(root.resolve("WEB-INF/classes/build-marker.txt"));
            LicenseRecoverLicenseState noRecord=inspect(root,missing,null,null);
            check(noRecord.localCondition==LicenseRecoverLicenseState.LocalCondition.NO_RECORD,"missing effective library record is explicit local evidence");
            check(noRecord.authorization==LicenseRecoverLicenseState.Authorization.UNVERIFIED
                    &&noRecord.acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,"missing record cannot exclude network or hardware fallback");
            put(root,"Register.xml","<root>PRIVATE_MACHINE_LOG_SENTINEL</root>");
            check(inspect(root,missing,null,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NO_RECORD,
                    "a machine log named Register.xml cannot substitute for the effective authorization record");
            check(!inspect(root,missing,null,null).evidence.contains("PRIVATE_MACHINE_LOG_SENTINEL"),
                    "machine log contents never appear in evidence");
            put(root,"WEB-INF/classes/config.xml","<root><reg><regType>1</regType><regName>UNUSED_SECRET</regName></reg></root>");
            check(inspect(root,missing,null,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NO_RECORD,
                    "a populated wrong-directory record must not stand in for the effective file");
            put(root,"WEB-INF/lib/config.xml","<root><reg><regType>1</regType><regName>REAL_LOCATION_SECRET</regName></reg></root>");
            check(inspect(root,missing,null,null).localCondition==LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,
                    "record presence alone never creates acceptance");
            Files.delete(root.resolve("WEB-INF/lib/config.xml"));
            check(inspect(root,missing,null,()->{try{put(root,"WEB-INF/lib/config.xml","<root/>");}catch(Exception e){throw new RuntimeException(e);}})
                    .localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,"a new record between passes invalidates a stale missing-record diagnosis");
            Files.delete(root.resolve("WEB-INF/lib/config.xml"));
            put(root,"config.xml","<root><reg><regType>1</regType><regName>PRIVATE_LICENSE_SENTINEL</regName></reg></root>");
            put(root,"WEB-INF/classes/config.xml","<root><SystemSoft><SoftVersionID>PRODUCT</SoftVersionID><regInfo>MODE-A,MODE-B</regInfo></SystemSoft></root>");
            put(root,"systemConfig.yml","global.system.VersionID=UNLICENSED-VERSION\nglobal.system.MySQLPassword=PRIVATE_DB_SECRET\n");
            LicenseRecoverReadOnlyJavaAlternateVerifier.Profile any=profile(root,LicenseRecoverReadOnlyJavaAlternateVerifier.Layout.XMT_ANY_MODE);
            LicenseRecoverReadOnlyJavaAlternateVerifier.LocalEvaluator engine=(bytes,product,mode,machine,now)->{
                check("PRODUCT".equals(product),"constructor product comes from actual startup XML");
                return new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(
                        "MODE-B".equals(mode)?LicenseRecoverLicenseState.LocalCondition.SATISFIED:LicenseRecoverLicenseState.LocalCondition.PRODUCT_MISMATCH,
                        "synthetic current native conditions",true,"MODE-B".equals(mode),true,false);
            };
            LicenseRecoverLicenseState accepted=inspect(root,any,engine,null);
            check(accepted.acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,"any configured product mode can accept even if the display version is absent");
            check(accepted.localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED,"accepted local predicate stays independently visible");
            check(accepted.authorization==LicenseRecoverLicenseState.Authorization.UNVERIFIED
                    &&accepted.codeIntegrity==LicenseRecoverLicenseState.CodeIntegrity.UNKNOWN,"acceptance does not fabricate native activation or Patch provenance");
            check(!accepted.evidence.contains("PRIVATE_")&&!accepted.evidence.contains("synthetic-machine"),"no license, database password or machine value in result");
            final int[] clockReads={0};
            LicenseRecoverLicenseState expiredDuringRecheck=LicenseRecoverReadOnlyJavaAlternateVerifier.verifyReviewed(root.toFile(),
                    new LicenseRecoverReadOnlyJavaAlternateVerifier.Profile[]{any},
                    (a,b,c,d,time)->new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(
                            time<2L?LicenseRecoverLicenseState.LocalCondition.SATISFIED:LicenseRecoverLicenseState.LocalCondition.EXPIRED,
                            "synthetic expiry boundary",time<2L,time<2L,true,false),
                    ()->clockReads[0]++==0?1L:3L,
                    new LicenseRecoverReadOnlyJavaMachineIdentity.Identity(true,"synthetic-machine","synthetic","synthetic identity"),null);
            check(clockReads[0]==2,"production-style clock is observed before and after the complete receipt recheck");
            check(expiredDuringRecheck.acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED
                    &&expiredDuringRecheck.localCondition==LicenseRecoverLicenseState.LocalCondition.EXPIRED,
                    "crossing an expiry boundary revokes the earlier positive rather than keeping a stale green");
            String before=LicenseRecoverReadOnlyJavaAlternateVerifier.inputSnapshot(root.toFile());
            check(inspect(root,any,(a,b,c,d,e)->new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(
                    LicenseRecoverLicenseState.LocalCondition.MACHINE_MISMATCH,"machine mismatch",false,false,true,false),null)
                    .localCondition==LicenseRecoverLicenseState.LocalCondition.MACHINE_MISMATCH,"machine mismatch remains a local diagnostic");
            check(inspect(root,any,(a,b,c,d,e)->new LicenseRecoverReadOnlyJavaAlternateVerifier.Check(
                    LicenseRecoverLicenseState.LocalCondition.QUOTA_EXCEEDED,"finite quota",true,true,true,true),null)
                    .acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,"a result requiring counter consumption cannot accept");
            check(inspect(root,any,engine,()->{try{put(root,"systemConfig.yml","global.system.VersionID=CHANGED\n");}catch(Exception e){throw new RuntimeException(e);}})
                    .acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,"configuration mutation invalidates a previously positive result");
            check(!before.equals(LicenseRecoverReadOnlyJavaAlternateVerifier.inputSnapshot(root.toFile())),"input receipt changes with consumed configuration");
            put(root,"systemConfig.yml","global.system.VersionID=UNLICENSED-VERSION\nspring.main.sources=other.Unknown\n");
            check(inspect(root,any,engine,null).acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                    "unreviewed root bootstrap properties cannot inherit an authorization proof");
            put(root,"systemConfig.yml","global.system.VersionID=UNLICENSED-VERSION\n");
            put(root,"WEB-INF/classes/application.properties","spring.datasource.password=OTHER_DB_SECRET\nspring.main.sources=fixture.Gate\n");
            check(inspect(root,any,engine,null).acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,
                    "irrelevant datasource credential changes do not falsely invalidate the authorization entry");
            put(root,"WEB-INF/classes/application.properties","spring.main.sources=other.Unknown\n");
            check(inspect(root,any,engine,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                    "changed bootstrap wiring cannot inherit a reviewed proof");
            put(root,"WEB-INF/classes/application.properties","spring.datasource.password=OTHER_DB_SECRET\nspring.main.sources=fixture.Gate\n");
            check(inspect(root,any,engine,null).acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,
                    "restored bootstrap wiring remains applicable before testing a new container resource");
            put(root,"WEB-INF/web.xml","<web-app/>");
            check(inspect(root,any,engine,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                    "new container wiring invalidates a reviewed absent-web.xml layout");
            Files.delete(root.resolve("WEB-INF/web.xml"));
            put(root,"META-INF/context.xml","<Context/>");
            check(inspect(root,any,engine,null).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                    "new container context invalidates the reviewed loading environment");
            Files.delete(root.resolve("META-INF/context.xml"));
            put(root,"config.xml","<root><reg><regType>1</regType><regType>3</regType><regName>x</regName></reg></root>");
            check(inspect(root,any,engine,null).localCondition==LicenseRecoverLicenseState.LocalCondition.MALFORMED,
                    "duplicate record fields cannot select an ambiguous branch");
            put(root,"config.xml","<!DOCTYPE x [<!ENTITY leak SYSTEM 'file:///not-read'>]><root/>");
            check(inspect(root,any,engine,null).localCondition==LicenseRecoverLicenseState.LocalCondition.MALFORMED,
                    "external entities are rejected without opening resources");
            put(root,"config.xml","<root><reg><regType>1</regType><regName>x</regName></reg></root>");
            put(root,"WEB-INF/classes/config.xml","<root><outer><SystemSoft><SoftVersionID>PRODUCT</SoftVersionID><regInfo>MODE-B</regInfo></SystemSoft></outer></root>");
            check(inspect(root,any,engine,null).acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,
                    "a nested SystemSoft section ignored by native startup cannot create acceptance");
            put(root,"WEB-INF/classes/Extra.class","broken");
            check(inspect(root,any,engine,null).isScanError(),"actual malformed application class is a scan error");
            Files.delete(root.resolve("WEB-INF/classes/Extra.class"));
            check(LicenseRecoverReadOnlyJavaAlternateVerifier.verify(root.toFile()).localCondition==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED,
                    "production does not import synthetic receipts or select by directory name");
            configuredEntries(root);
            yx305Entry(root);
            ptEntry(root);
            ytCloudCandidate(root);
            configuredProofBoundaries(root);
            reviewedDs501Backups(root,"DS50108","DS50108-entry-20261108",
                    "WEB-INF/classes/config.xml.20261115073819.preoneclick.bak",
                    "WEB-INF/classes/config.xml.20261126014217.preoneclick.bak");
            reviewedDs501Backups(root,"DS50109","DS50109-entry-20261108",
                    "WEB-INF/classes/config.xml.20261115073829.preoneclick.bak",
                    "WEB-INF/classes/config.xml.20261126014228.preoneclick.bak");
            System.out.println("LicenseRecoverReadOnlyJavaAlternateVerifierTest: "+checks+" checks passed");
        }finally {
            try(java.util.stream.Stream<Path> stream=Files.walk(root)){
                stream.sorted(Comparator.reverseOrder()).forEach(p->{try{Files.delete(p);}catch(Exception e){throw new RuntimeException(e);}});
            }
        }
    }
}
