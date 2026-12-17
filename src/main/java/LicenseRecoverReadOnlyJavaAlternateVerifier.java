import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.LongSupplier;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

/** Audited alternate Java entry paths. No vendor classes, registration writes or target processes. */
public final class LicenseRecoverReadOnlyJavaAlternateVerifier {
    private LicenseRecoverReadOnlyJavaAlternateVerifier() { }
    enum Layout { DEFAULT_LIBRARY, SERVLET_ROOT, DATABASE_PRODUCT_CHAIN, XMT_ANY_MODE,
        LIBRARY_LOCAL_ENTRY, QT30_LOCAL_ENTRY, PT_LOCAL_ENTRY, PT_LOCAL_ENTRY_STRICT, XMT_LOCAL_ENTRY,
        YT_MAPPED_LOCAL_ENTRY, YT_GENERIC_LOCAL_ENTRY, YT_CLOUD_PRIOR_LOCAL_ENTRY,
        YX305_CLASSES_LOCAL_ENTRY }
    static final class Profile {
        final String id, anchor, anchorHash, classes, libraries, wiring;
        final int classCount, libraryCount;
        final Layout layout;
        Profile(String id,String anchor,String anchorHash,int classCount,String classes,
                int libraryCount,String libraries,String wiring,Layout layout) {
            this.id=id;this.anchor=anchor;this.anchorHash=anchorHash;this.classCount=classCount;
            this.classes=classes;this.libraryCount=libraryCount;this.libraries=libraries;
            this.wiring=wiring;this.layout=layout;
        }
        boolean matches(Snapshot s) {
            return classCount==s.classes.size() && libraryCount==s.libraries.size()
                    && classes.equals(digest(s.classes)) && libraries.equals(digest(s.libraries))
                    && wiring.equals(reviewedWiringDigest(this,s.wiring));
        }
    }
    // DS50108/09's reviewed startup reads the exact classpath resource config.xml;
    // their J1/J3 registration constructors read WEB-INF/lib/config.xml. The
    // listed pre-one-click copies are not selected by either path. Keep them in
    // Snapshot.wiring and Snapshot.identity so a change during either observation
    // still withdraws the result. Any other added resource remains sealed.
    private static final String DS50108_REVIEW_ID="DS50108-entry-20261108";
    private static final Set<String> DS50108_INERT_CONFIG_COPIES=new HashSet<String>(Arrays.asList(
            "classes/config.xml.20261115073819.preoneclick.bak",
            "classes/config.xml.20261126014217.preoneclick.bak"));
    private static final String DS50109_REVIEW_ID="DS50109-entry-20261108";
    private static final Set<String> DS50109_INERT_CONFIG_COPIES=new HashSet<String>(Arrays.asList(
            "classes/config.xml.20261115073829.preoneclick.bak",
            "classes/config.xml.20261126014228.preoneclick.bak"));
    private static String reviewedWiringDigest(Profile p,Map<String,Item> wiring) {
        Set<String> copies=DS50108_REVIEW_ID.equals(p.id)?DS50108_INERT_CONFIG_COPIES
                :DS50109_REVIEW_ID.equals(p.id)?DS50109_INERT_CONFIG_COPIES:null;
        if(copies==null)return digest(wiring);
        StringBuilder b=new StringBuilder();
        for(Map.Entry<String,Item> e:wiring.entrySet()) {
            if(copies.contains(e.getKey()))continue;
            b.append(e.getValue().sha).append("  ").append(e.getKey()).append('\n');
        }
        return sha(b.toString().getBytes(StandardCharsets.UTF_8));
    }
    // Exact code/bootstrap reviews: docs/JAVA_ALTERNATE_ENTRY_AUDIT.md and JAVA_CURRENT_LOCAL_AUDIT_20261108.md.
    private static final Profile[] REVIEWED = {
        // Current code/resource variants; each layout bounds its own acceptance or diagnostic result.
        new Profile("DS50108-entry-20261108","com/itmc/register/service/RegisterListener.class","e9036df8f40fc800d344a6b8f134fb48ceca75812d48d30e6228f900f976fe12",966,"50f54336e3ccdab70e26c30b8182285b302e67770aa18f0485072afebdaa4992",160,"8117318eb47a1ab4950adf173efc9fec13a7c98632cf86cc741cc5f2855790fc","1949de1b30639a9760d69725d3ab0219de8bcc556f80fa6afa1f31cc33eb5025",Layout.LIBRARY_LOCAL_ENTRY),
        new Profile("DS50109-entry-20261108","com/itmc/register/service/RegisterListener.class","d6485da42fbd525cccb26365f05a8fffa9f946b5995b491118e84d3d89374264",738,"47e53db1bfde161a8799ee26bdca4b4b9df8b2310d5cc00e3c4eca04477f7f1b",136,"a167474b8a8bbd1889f2cd8503b6a61fda401f1e2cd1dc26c2fcb0203e0fc344","540f2eadb2b8741534a03fba5a38dab70f0134e06c4d363f7a37dfe8fe4b8594",Layout.LIBRARY_LOCAL_ENTRY),
        new Profile("PT0405-entry-20261108","com/common/sys/configuration/SysParamInit.class","aea6455c0f9d486d70fa5804ac4dcc55469a8c2425f4b3fe1a60ce7359840a5c",512,"1d374e83dfc555ef50ea59c5cd8b0dd06313727fc64c641ca17864ff2b010ebf",254,"ace299f610130c22aeae1440f84eb0380e90fb085bb10642b1870a7b46e1117f","529d31c5338ff153ef7cb0f254e0e516c29cee81ceae9b868f99f5d497f3d020",Layout.SERVLET_ROOT),
        // PT0401-05 share the same complete class/JAR set; only sealed startup resources differ.
        // The profile id is a review receipt, never a directory-name selector.
        new Profile("PT0401-entry-20261209","com/common/sys/configuration/SysParamInit.class","aea6455c0f9d486d70fa5804ac4dcc55469a8c2425f4b3fe1a60ce7359840a5c",513,"0216dfa783cfcfeff545843e9b388d6b21abb1885ee7996487441923189e79bf",254,"ace299f610130c22aeae1440f84eb0380e90fb085bb10642b1870a7b46e1117f","0d66105ccb981ca853558e1834e1b2a49d1ef1cad9e6a07437780dba63b0620a",Layout.PT_LOCAL_ENTRY),
        new Profile("PT0402-entry-20261209","com/common/sys/configuration/SysParamInit.class","aea6455c0f9d486d70fa5804ac4dcc55469a8c2425f4b3fe1a60ce7359840a5c",513,"0216dfa783cfcfeff545843e9b388d6b21abb1885ee7996487441923189e79bf",254,"ace299f610130c22aeae1440f84eb0380e90fb085bb10642b1870a7b46e1117f","03dd1eb58dc9c077bb67a2d8ce2102e7ce370c1a6f2bc69ed754900a7d1b641b",Layout.PT_LOCAL_ENTRY),
        new Profile("PT0403-entry-20261209","com/common/sys/configuration/SysParamInit.class","aea6455c0f9d486d70fa5804ac4dcc55469a8c2425f4b3fe1a60ce7359840a5c",513,"0216dfa783cfcfeff545843e9b388d6b21abb1885ee7996487441923189e79bf",254,"ace299f610130c22aeae1440f84eb0380e90fb085bb10642b1870a7b46e1117f","08b0e0d05a14ed97d55558f6a0fefc2d3c4d512c469c7ef2096c46812b361ffb",Layout.PT_LOCAL_ENTRY),
        new Profile("PT0404-entry-20261209","com/common/sys/configuration/SysParamInit.class","aea6455c0f9d486d70fa5804ac4dcc55469a8c2425f4b3fe1a60ce7359840a5c",513,"0216dfa783cfcfeff545843e9b388d6b21abb1885ee7996487441923189e79bf",254,"ace299f610130c22aeae1440f84eb0380e90fb085bb10642b1870a7b46e1117f","48ded81ac84d941debf1047a86ff1138f65af8a6d6edcce56df75c44b6f84a60",Layout.PT_LOCAL_ENTRY),
        new Profile("PT0405-entry-20261209","com/common/sys/configuration/SysParamInit.class","aea6455c0f9d486d70fa5804ac4dcc55469a8c2425f4b3fe1a60ce7359840a5c",513,"0216dfa783cfcfeff545843e9b388d6b21abb1885ee7996487441923189e79bf",254,"ace299f610130c22aeae1440f84eb0380e90fb085bb10642b1870a7b46e1117f","353db50760c0bd31e0928fd49a20d59bd5f09a8314d5f6b6a2eedf82701f513e",Layout.PT_LOCAL_ENTRY),
        // The 533-class PT build adds a strict registerTimeValid(endDate.after(now))
        // check before setting REGISTER_FLAG. It retains the J1 component, product
        // selection and XssFilter gate, but has its own complete class/resource receipts.
        new Profile("PT0401-strict-entry-20261217","com/common/sys/configuration/SysParamInit.class","a07a6240c0d82890912478c1c427a352a47928b611f9d902f39fc5f43e453fc5",533,"bcbce7dfe097fcc1beace8f63fcd374c22e331e21b7c5d7f4abd58dc42c1e99e",254,"ace299f610130c22aeae1440f84eb0380e90fb085bb10642b1870a7b46e1117f","6a4ddefb05dac776e59cd36076ab7b9573f41114b08e78be355e2ceff30d9b5b",Layout.PT_LOCAL_ENTRY_STRICT),
        new Profile("PT0402-05-strict-entry-20261217","com/common/sys/configuration/SysParamInit.class","a07a6240c0d82890912478c1c427a352a47928b611f9d902f39fc5f43e453fc5",533,"bcbce7dfe097fcc1beace8f63fcd374c22e331e21b7c5d7f4abd58dc42c1e99e",254,"ace299f610130c22aeae1440f84eb0380e90fb085bb10642b1870a7b46e1117f","e14bdf3bbf239e442eaff3b8716b8747ec10022b2f5e307c77f936721e5eaab3",Layout.PT_LOCAL_ENTRY_STRICT),
        new Profile("QT100101-entry-20261108","com/itmc/register/service/RegisterListener.class","0dfd053113cd98d709473a5c52c2d1875108d017e6ea6167a26ff9f145d900d6",281,"54f2fd6fa37d7028f7a76c3f8069622574d070fbc0a0a43319fcfa4f3606d592",147,"2a793f281f5d6d01f79234161022b02bbd0e6b2881ba585fdad54e31107961f9","2d93664f32c1728b6a3c3ba63736e34bad5c747081f689363e30fb12b998e52f",Layout.LIBRARY_LOCAL_ENTRY),
        new Profile("QT30-local-entry-20261108","cn/itmc/analysis/common/sys/configuration/SysParamInit.class","1864277050a2ce63adeb51a3f5521bf533203c5b3059a5c0cc692b8fba95d618",377,"a79473e7892b9c6ef7eaf7ae35f9f2e86799e8755a28400e532eb5d247203fb1",118,"34c61eb026103cbe50d657faac21be56670e3fd051a91ed2dad1a78c6867efab","e5c411a91cdb8cb61646f50c7149a5d726c8a11284b91166da04c2ebe480aea1",Layout.QT30_LOCAL_ENTRY),
        new Profile("QT30-legacy-wiring-local-20261218","cn/itmc/analysis/common/sys/configuration/SysParamInit.class","1864277050a2ce63adeb51a3f5521bf533203c5b3059a5c0cc692b8fba95d618",377,"a79473e7892b9c6ef7eaf7ae35f9f2e86799e8755a28400e532eb5d247203fb1",118,"34c61eb026103cbe50d657faac21be56670e3fd051a91ed2dad1a78c6867efab","a995ce5b0ecd8adefcdce6751db4e010b2ca2fecb8cb50d8366cb54e14d07415",Layout.QT30_LOCAL_ENTRY),
        // Current XMT0102 has the same J1 component but a distinct complete application build.
        // Its actual constructor product comes from classes/SystemSoft, not the XMT01 family name.
        new Profile("XMT0102-entry-20261209","com/itmc/register/service/RegisterListener.class","6f4f4a9f6b1a464fefb2b47f928fe8997346511d6c8b30b76f8e581ab0822571",225,"4a8c2c2092fef40d8dfc8ade4146c1b5c872694b829c153d823e70b70fa05f65",107,"48a6251e4786b5a16d399269e70d35e76248f6478482822611758f1d790964cc","9c5a5b409bce3df0d5855d40792bc297cc51a2472c0ed4c0db1318b78e0fbff4",Layout.XMT_LOCAL_ENTRY),
        // YX030505 starts from the first classpath SystemSoft and gates all requests on REGISTER_FLAG.
        // Generated Lucene/SQLite data under three reviewed business folders is not startup wiring.
        new Profile("YX030505-entry-20261209","com/itmc/utils/ProjectApplicationRunner.class","20135d3624062c3746fe13e01ff90fe3a66953babe5cab94d1857da741dd2243",415,"739485f0a5c6cfe5a6d096e14bc62e16a3a45e598fad912bbc73778c50e11c32",147,"e5af0d9ecb8d0211a40db7e4ef6f672bba841b9bbcc4bd14a347f9ac537651c5","818894286a1746cd08f29bd1bcecd6bd73fee3a3d8ab11953935b3ca919c8f20",Layout.YX305_CLASSES_LOCAL_ENTRY),
        new Profile("XMT0106-entry-20261108","com/itmc/register/service/RegisterListener.class","3a60505c228eb529cee51f5be058c9774d2134799b51b28ca8fe0b87073028ce",225,"6a5d688cfba6751acd006fb703a0f724e490d5ea0dbf02821f64c33590aba6e9",107,"48a6251e4786b5a16d399269e70d35e76248f6478482822611758f1d790964cc","e7c5ea418ef9ab3c7cdf04443b71ce0967ef1ca49eee348d2100248d3f44d4bf",Layout.XMT_LOCAL_ENTRY),
        new Profile("YT00123-entry-20261108","com/common/sys/configuration/SysParamInit.class","3a376103f2200bdf9dea33be43b8d0e907877701968d1cfc7ec4c8fe8ff9874b",664,"62eb86c5f351f12430961958f595566baa5a011018092bee74ae2312a35064d6",278,"db7e6ddf97496f6a485d923265d5ca440ab78079376bc34c4add846eb8ae672c","ec4eba595c24a3f6a528cc177367247fd61d6ae0c23bad9df86f3add21333503",Layout.YT_MAPPED_LOCAL_ENTRY),
        new Profile("YT00138-entry-20261108","com/common/sys/configuration/SysParamInit.class","3a376103f2200bdf9dea33be43b8d0e907877701968d1cfc7ec4c8fe8ff9874b",664,"a4e9ed3e5410e095cebf07c5d9aba6db5ff911d4f18269bd7f17166424d25192",278,"db7e6ddf97496f6a485d923265d5ca440ab78079376bc34c4add846eb8ae672c","466760bf23f0331b3800522bda80b6938a9edaee71f5bc0485b54ca34367d120",Layout.YT_GENERIC_LOCAL_ENTRY),
        // These current YT builds have an earlier network-selected product mapping.
        // Their generic YT001 local condition is useful evidence, not whole-entry acceptance.
        new Profile("YT00127-cloud-entry-20261209","com/common/sys/configuration/SysParamInit.class","622b31a224bfce2fa0c39556e834c6f75d571528df8494a76c9ed4e289e1566c",668,"0b9241114b1b661f8a3c34647f158a6ef4180a03f6fee499693e880162291faf",278,"db7e6ddf97496f6a485d923265d5ca440ab78079376bc34c4add846eb8ae672c","6fa6d72d1fbf02e37a2deea2c7fbdeab33e485dfa81a7baa81560628c1245d03",Layout.YT_CLOUD_PRIOR_LOCAL_ENTRY),
        new Profile("YT00128-29-cloud-entry-20261209","com/common/sys/configuration/SysParamInit.class","622b31a224bfce2fa0c39556e834c6f75d571528df8494a76c9ed4e289e1566c",668,"0b9241114b1b661f8a3c34647f158a6ef4180a03f6fee499693e880162291faf",278,"db7e6ddf97496f6a485d923265d5ca440ab78079376bc34c4add846eb8ae672c","8269bb51b9193018bcd4889d78929dd4946d4407ca0835dc490b0b87762db3da",Layout.YT_CLOUD_PRIOR_LOCAL_ENTRY),
        new Profile("QT1001-entry-20261031","com/itmc/register/service/RegisterListener.class",
                "0dfd053113cd98d709473a5c52c2d1875108d017e6ea6167a26ff9f145d900d6",281,
                "54f2fd6fa37d7028f7a76c3f8069622574d070fbc0a0a43319fcfa4f3606d592",147,
                "2a793f281f5d6d01f79234161022b02bbd0e6b2881ba585fdad54e31107961f9",
                "cb25ed2030de926c9559fcb8f6f077d5c84a8ed056b50c683eff3c5bfac16e78",Layout.DEFAULT_LIBRARY),
        new Profile("QT30-entry-20261031","cn/itmc/analysis/common/sys/configuration/SysParamInit.class",
                "1864277050a2ce63adeb51a3f5521bf533203c5b3059a5c0cc692b8fba95d618",377,
                "a79473e7892b9c6ef7eaf7ae35f9f2e86799e8755a28400e532eb5d247203fb1",118,
                "34c61eb026103cbe50d657faac21be56670e3fd051a91ed2dad1a78c6867efab",
                "a995ce5b0ecd8adefcdce6751db4e010b2ca2fecb8cb50d8366cb54e14d07415",Layout.SERVLET_ROOT),
        new Profile("XMT-legacy-entry-20261031","com/itmc/register/service/RegisterListener.class",
                "3a60505c228eb529cee51f5be058c9774d2134799b51b28ca8fe0b87073028ce",225,
                "6a5d688cfba6751acd006fb703a0f724e490d5ea0dbf02821f64c33590aba6e9",107,
                "48a6251e4786b5a16d399269e70d35e76248f6478482822611758f1d790964cc",
                "9b21ce15dfdb401126debc8e6ed91085542dbd5e7d54c75b4c2bdc7fd90b775a",Layout.SERVLET_ROOT),
        new Profile("XMT-any-mode-entry-20261031","com/itmc/register/service/RegisterListener.class",
                "4ce4929c691401ec201ae09701fb86ddf35e9f62b511378c362f7447344f7bb9",259,
                "edd7534d2ceeb05f57050eba0020610cf105800dfe6de28d837de276b766f449",154,
                "49b5574dfe3c710dd628bb9e033e47c15d709d6dfb63fea4325f9c5cc3a5bd24",
                "b2587c8088d33f6cf8775effa3145c0922341b22bbd7bb9155c845b0a4dac7bf",Layout.XMT_ANY_MODE),
        new Profile("YT-product-chain-entry-20261031","com/common/sys/configuration/SysParamInit.class",
                "3a376103f2200bdf9dea33be43b8d0e907877701968d1cfc7ec4c8fe8ff9874b",664,
                "a4e9ed3e5410e095cebf07c5d9aba6db5ff911d4f18269bd7f17166424d25192",278,
                "db7e6ddf97496f6a485d923265d5ca440ab78079376bc34c4add846eb8ae672c",
                "79c7a275996e7ab045d0d67ed6052a231e27e9dd3d15252d30b5617a46ebaa40",Layout.DATABASE_PRODUCT_CHAIN),
        new Profile("YT-product-chain-entry-20261102","com/common/sys/configuration/SysParamInit.class",
                "3a376103f2200bdf9dea33be43b8d0e907877701968d1cfc7ec4c8fe8ff9874b",664,
                "62eb86c5f351f12430961958f595566baa5a011018092bee74ae2312a35064d6",278,
                "db7e6ddf97496f6a485d923265d5ca440ab78079376bc34c4add846eb8ae672c",
                "485300fc386d6fcdedc03b05381fe3e0406fc155c6baf0679efd62c97ffbfe83",Layout.DATABASE_PRODUCT_CHAIN)
    };
    private static final String[] INPUTS={"config.xml","WEB-INF/classes/config.xml","data/config.xml",
            "data/system.json","systemConfig.yml","WEB-INF/lib/config.xml","WEB-INF/web.xml"};
    private static final Set<String> DB_VALUES=new HashSet<String>(Arrays.asList(
            "spring.datasource.url","spring.datasource.username","spring.datasource.password",
            "spring.datasource.druid.url","spring.datasource.druid.username","spring.datasource.druid.password"));

    public static LicenseRecoverLicenseState verify(File appRoot) {
        return verifyAnchored(appRoot,REVIEWED);
    }

    /** Exact reviewed PT build: return the constructor product from its own startup inputs. */
    static String reviewedPtRuntimeProduct(File appRoot,String softVersionId) {
        if(appRoot==null||softVersionId==null||!softVersionId.matches("(?i)PT[0-9]{4,6}"))return null;
        try {
            Snapshot first=snapshot(appRoot.toPath());
            boolean matched=false;
            for(Profile profile:REVIEWED)if(profile.layout==Layout.PT_LOCAL_ENTRY_STRICT
                    &&profile.matches(first)){matched=true;break;}
            if(!matched)return null;
            Item metadata=first.inputs.get("data/config.xml"),yaml=first.inputs.get("systemConfig.yml");
            if(metadata==null||yaml==null)return null;
            String product=element(xml(metadata.bytes),"SystemSoft","SoftVersionID");
            String version=properties(yaml.bytes).getProperty("global.system.VersionID");
            if(!token(product)||!softVersionId.equalsIgnoreCase(version)
                    ||!softVersionId.toUpperCase(Locale.ROOT).startsWith(product.toUpperCase(Locale.ROOT)))
                return null;
            Snapshot second=snapshot(appRoot.toPath());
            if(!first.identity().equals(second.identity()))return null;
            return product;
        }catch(Exception unavailable){return null;}
    }

    /** Reviewed QT30 startup constructs the first configured product, independently of the site name. */
    static String reviewedQt30RuntimeProduct(File appRoot,String softVersionId) {
        if(appRoot==null||softVersionId==null||!softVersionId.matches("(?i)QT30[0-9]{3}"))return null;
        try {
            Snapshot first=snapshot(appRoot.toPath());
            boolean matched=false;
            for(Profile profile:REVIEWED)if(profile.layout==Layout.QT30_LOCAL_ENTRY
                    &&profile.matches(first)){matched=true;break;}
            if(!matched)return null;
            Item metadata=first.inputs.get("data/config.xml"),yaml=first.inputs.get("systemConfig.yml");
            if(metadata==null||yaml==null)return null;
            String configured=element(xml(metadata.bytes),"SystemSoft","SoftVersionID");
            String version=properties(yaml.bytes).getProperty("global.system.VersionID");
            if(!tokens(configured)||!softVersionId.equalsIgnoreCase(version))return null;
            String product=configured.split(",",-1)[0];
            Snapshot second=snapshot(appRoot.toPath());
            return first.identity().equals(second.identity())?product:null;
        }catch(Exception unavailable){return null;}
    }

    /** An unchanged anchor can belong to several complete builds. It is only a candidate filter. */
    static LicenseRecoverLicenseState verifyAnchored(File appRoot,Profile[] profiles) {
        if(appRoot==null)return LicenseRecoverLicenseState.unverified("缺少 Java 应用目录");
        try {
            List<Profile> candidates=new ArrayList<Profile>();
            Map<Path,Item> anchors=new HashMap<Path,Item>();
            for(Profile profile:profiles) {
                if(!valid(profile))return LicenseRecoverLicenseState.scanError("Java 备用入口审核凭据损坏");
                Path anchor=appRoot.toPath().resolve("WEB-INF/classes").resolve(profile.anchor);
                if(!anchors.containsKey(anchor))anchors.put(anchor,optional(anchor,false,false));
                Item item=anchors.get(anchor);
                if(item!=null && profile.anchorHash.equals(item.sha))
                    candidates.add(profile);
            }
            return candidates.isEmpty()?LicenseRecoverLicenseState.unverified("Java 备用授权入口未匹配已审核的入口锚点")
                    :verifyReviewed(appRoot,candidates.toArray(new Profile[candidates.size()]),null,System::currentTimeMillis,null,null);
        }catch(LinkedInput|Changed e){return LicenseRecoverLicenseState.unverified("Java 备用入口链接布局或读取期间变化");}
        catch(IOException|SecurityException e){return LicenseRecoverLicenseState.scanError("Java 备用入口读取失败: "+e.getClass().getSimpleName());}
    }

    /** Opaque current code/configuration receipt, also used by the coordinator's final recheck. */
    public static String inputSnapshot(File root)throws IOException {return snapshot(root.toPath()).identity();}
    static final class Check {
        final LicenseRecoverLicenseState.LocalCondition condition;
        final String reason;final boolean nativePass,productPass,selected,writes;
        Check(LicenseRecoverLicenseState.LocalCondition condition,String reason,boolean nativePass,
              boolean productPass,boolean selected,boolean writes) {
            this.condition=condition;this.reason=reason;this.nativePass=nativePass;
            this.productPass=productPass;this.selected=selected;this.writes=writes;
        }
    }
    interface LocalEvaluator {
        Check check(byte[] config,String product,String mode,LicenseRecoverReadOnlyJavaMachineIdentity.Identity identity,long now);
    }
    // Package-private synthetic seam; production cannot import a profile or a successful result.
    static LicenseRecoverLicenseState verifyReviewed(File root,Profile[] profiles,LocalEvaluator evaluator,
            long now,LicenseRecoverReadOnlyJavaMachineIdentity.Identity identity,Runnable beforeRecheck) {
        return verifyReviewed(root,profiles,evaluator,()->now,identity,beforeRecheck);
    }
    /** Production reads current time after the final receipt; fixtures may supply a controlled clock. */
    static LicenseRecoverLicenseState verifyReviewed(File root,Profile[] profiles,LocalEvaluator evaluator,
            LongSupplier clock,LicenseRecoverReadOnlyJavaMachineIdentity.Identity identity,Runnable beforeRecheck) {
        try {
            // The reviewed YX305 entry loads config.xml from the classpath root.
            // Its large Lucene/SQLite business data is not on that bootstrap path.
            boolean yx305Only=profiles.length>0;
            for(Profile profile:profiles)if(profile==null||profile.layout!=Layout.YX305_CLASSES_LOCAL_ENTRY)
                yx305Only=false;
            boolean ytCloudOnly=profiles.length>0;
            for(Profile profile:profiles)if(profile==null||profile.layout!=Layout.YT_CLOUD_PRIOR_LOCAL_ENTRY)
                ytCloudOnly=false;
            Snapshot first=snapshot(root.toPath(),yx305Only,ytCloudOnly);
            for(Profile profile:profiles) {
                if(!valid(profile))return LicenseRecoverLicenseState.scanError("Java 备用入口审核凭据损坏");
                if(!profile.matches(first))continue;
                if(libraryLayout(profile.layout) && (!root.getAbsolutePath().matches("[A-Za-z0-9_:/\\\\.\\-]+")
                        || root.getAbsolutePath().contains("classes")))
                    return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,
                            "默认注册组件的 CodeSource 路径替换需要额外审核，未选择看似有效的其他注册文件");
                evaluate(profile,first,evaluator,clock.getAsLong(),identity);
                if(beforeRecheck!=null)beforeRecheck.run();
                Snapshot second=snapshot(root.toPath(),yx305Only,ytCloudOnly);
                if(!profile.matches(second)||!first.identity().equals(second.identity()))
                    return LicenseRecoverLicenseState.unverified("Java 备用入口代码或配置在读取期间变化");
                // A complete dependency re-read may cross an expiry boundary.
                // Recompute from the final matching inputs and the current clock.
                return evaluate(profile,second,evaluator,clock.getAsLong(),identity);
            }
            return LicenseRecoverLicenseState.unverified("当前 Java 代码、依赖或启动资源不匹配已审核的备用入口");
        }catch(NoSuchFileException|LinkedInput|Changed e){return LicenseRecoverLicenseState.unverified("Java 备用入口证据缺失、链接布局或读取期间变化");}
        catch(IOException|SecurityException e){return LicenseRecoverLicenseState.scanError("Java 备用入口只读读取失败: "+e.getClass().getSimpleName());}
        catch(Exception e){return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.MALFORMED,
                "当前 Java 授权配置无法按已审核结构解析；没有推断其他授权分支");}
    }
    private static LicenseRecoverLicenseState evaluate(Profile p,Snapshot s,LocalEvaluator evaluator,long now,
            LicenseRecoverReadOnlyJavaMachineIdentity.Identity identity)throws Exception {
        String effective=libraryLayout(p.layout)?"WEB-INF/lib/config.xml"
                :p.layout==Layout.YX305_CLASSES_LOCAL_ENTRY?"WEB-INF/classes/config.xml":"config.xml";
        Item record=s.inputs.get(effective);
        String prefix="审核入口 "+p.id+"：";
        if(record==null)return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.NO_RECORD,
                prefix+"当前生效路径 "+effective+" 缺失；其他目录的 config.xml 不能替代它；"
                +(p.layout==Layout.DATABASE_PRODUCT_CHAIN?"启动还读取数据库产品信息并尝试产品映射、data/system.json 与通用产品后备；":"")
                +"网络/HASP 或其他注册后备尚未证明失败，整体授权仍待核");
        Document config=xml(record.bytes);
        String type=element(config,"reg","regType"),name=element(config,"reg","regName");
        if(name==null||name.isEmpty())return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.NO_RECORD,
                prefix+"已定位 "+effective+"，但没有本地授权载荷；其他授权分支仍待核");
        if(configuredLocalLayout(p.layout))return evaluateConfiguredLocal(p,s,evaluator,now,identity,record,prefix,type);
        if(p.layout!=Layout.XMT_ANY_MODE || !"1".equals(type))
            return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,
                    prefix+"已定位当前注册文件；该构建的本地、网络/HASP 与产品后备尚未全部闭合，不能依据载荷存在认定有效");
        Item system=s.inputs.get("WEB-INF/classes/config.xml"),properties=s.inputs.get("systemConfig.yml");
        if(system==null||properties==null)return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,
                prefix+"缺少确定构造产品与实际产品模式的启动配置");
        Document productConfig=xml(system.bytes);
        String product=element(productConfig,"SystemSoft","SoftVersionID");
        String configured=element(productConfig,"SystemSoft","regInfo");
        Properties props=properties(properties.bytes);
        for(String key:props.stringPropertyNames())if(!key.matches("global\\.system\\.[A-Za-z0-9._-]+"))
            return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,
                    prefix+"系统属性包含未审核的启动配置键，不能复用当前入口证明");
        String version=props.getProperty("global.system.VersionID");
        if(!token(product)||!token(version)||configured==null||!configured.matches("[A-Za-z0-9._-]+(,[A-Za-z0-9._-]+)*"))
            return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.MALFORMED,
                    prefix+"产品选择配置缺失、重复或包含未审核形式，未调用注册组件");
        if(identity==null)identity=LicenseRecoverReadOnlyJavaMachineIdentity.current();
        LinkedHashSet<String> modes=new LinkedHashSet<String>(Arrays.asList(configured.split(",")));modes.add(version);
        Check local=null;
        for(String mode:modes) {
            Check check=evaluator==null?checkLocal(record.bytes,product,mode,identity,now)
                    :evaluator.check(record.bytes,product,mode,identity,now);
            local=check;
            if(check.nativePass && check.productPass && check.selected && !check.writes)
                return LicenseRecoverLicenseState.authorizationAcceptance(prefix
                        +"完整应用类、依赖及启动资源精确匹配；独立本地机器/期限/无限计次条件通过；"
                        +"实际配置产品集合的任一模式匹配，当前授权入口接受；未执行厂商代码或消耗计次；不证明厂商签发或 Patch 来源",
                        LicenseRecoverLicenseState.LocalCondition.SATISFIED);
        }
        return LicenseRecoverLicenseState.localObservation(local==null?LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED:local.condition,
                prefix+(local==null?"没有可审核的本地结果":local.reason)+"；未证明网络/HASP 后备与运行态，整体仍待核");
    }
    private static boolean libraryLayout(Layout layout) {
        return layout==Layout.DEFAULT_LIBRARY||layout==Layout.LIBRARY_LOCAL_ENTRY;
    }
    private static boolean configuredLocalLayout(Layout layout) {
        return layout==Layout.LIBRARY_LOCAL_ENTRY||layout==Layout.QT30_LOCAL_ENTRY||layout==Layout.PT_LOCAL_ENTRY
                ||layout==Layout.PT_LOCAL_ENTRY_STRICT
                ||layout==Layout.XMT_LOCAL_ENTRY||layout==Layout.YT_MAPPED_LOCAL_ENTRY
                ||layout==Layout.YT_GENERIC_LOCAL_ENTRY||layout==Layout.YT_CLOUD_PRIOR_LOCAL_ENTRY
                ||layout==Layout.YX305_CLASSES_LOCAL_ENTRY;
    }
    /** Current registration/product gate only; deployment/DB health and running process state are separate. */
    private static LicenseRecoverLicenseState evaluateConfiguredLocal(Profile p,Snapshot s,LocalEvaluator evaluator,
            long now,LicenseRecoverReadOnlyJavaMachineIdentity.Identity identity,Item record,String prefix,String type)throws Exception {
        if(!"1".equals(type))return configuredUnsupported(prefix,"当前模式不是已审核的本地优先分支；先行联网/HASP 未闭合");
        Item properties=s.inputs.get("systemConfig.yml");
        if(properties==null)return configuredUnsupported(prefix,"缺少确定实际产品模式的 systemConfig.yml");
        Properties props=properties(properties.bytes);
        for(String key:props.stringPropertyNames())if(!key.matches("global\\.system\\.[A-Za-z0-9._-]+"))
            return configuredUnsupported(prefix,"系统属性含未审核启动键，不能计算该入口的当前本地条件");
        String version=props.getProperty("global.system.VersionID");
        if(!token(version))return configuredUnsupported(prefix,"实际产品模式没有可靠来源");
        LinkedHashSet<String> products=new LinkedHashSet<String>(),modes=new LinkedHashSet<String>();
        String selection;
        if(p.layout==Layout.YT_MAPPED_LOCAL_ENTRY) {
            // The complete reviewed Global class fixes this mapping; the display directory is unused.
            if(!"YT00123".equals(version))return configuredUnsupported(prefix,"当前模式超出已审核的映射产品分支");
            products.add("QT1001");modes.add("QT100105");modes.add("QT100109");
            selection="固定映射的构造产品及替代产品范围";
        } else if(p.layout==Layout.YT_GENERIC_LOCAL_ENTRY) {
            if(!"YT00138".equals(version))return configuredUnsupported(prefix,"当前模式超出已审核的通用产品后备分支");
            products.add("YT001");modes.add(version);selection="通用产品后备的构造产品及当前产品范围";
        } else if(p.layout==Layout.YT_CLOUD_PRIOR_LOCAL_ENTRY) {
            products.add("YT001");modes.add(version);
            selection="动态云端映射之后的通用 YT001 候选及当前产品范围";
        } else {
            String metadata=p.layout==Layout.QT30_LOCAL_ENTRY||p.layout==Layout.PT_LOCAL_ENTRY
                    ||p.layout==Layout.PT_LOCAL_ENTRY_STRICT
                    ?"data/config.xml":"WEB-INF/classes/config.xml";
            Item system=s.inputs.get(metadata);
            if(system==null)return configuredUnsupported(prefix,"缺少确定构造产品与产品范围的实际元数据 "+metadata);
            Document productConfig=xml(system.bytes);
            if(p.layout==Layout.LIBRARY_LOCAL_ENTRY) {
                String product=lastSystemSoftValue(productConfig);
                if(!token(product))return configuredUnsupported(prefix,"SystemSoft 最后赋值的构造产品形式未审核");
                products.add(product);modes.add(version);selection="SystemSoft 最后赋值的构造产品及当前产品范围";
            } else if(p.layout==Layout.PT_LOCAL_ENTRY||p.layout==Layout.PT_LOCAL_ENTRY_STRICT) {
                // IXmlUtil writes _SYS_PRODUCT_ID from data/SystemSoft/SoftVersionID;
                // DataSourceConfig writes _SYS_PRODUCT_NUM from the root VersionID.
                // RegisterUtil constructs exactly that product and tests each split mode.
                String product=element(productConfig,"SystemSoft","SoftVersionID");
                if(!token(product))return configuredUnsupported(prefix,"PT 构造产品缺失、重复或形式未审核");
                products.add(product);modes.add(version);
                selection="PT 实际元数据的构造产品及当前产品范围";
            } else if(p.layout==Layout.YX305_CLASSES_LOCAL_ENTRY) {
                // IXmlUtil writes PRODUCT_ALL_NUM from the first classpath
                // SystemSoft/SoftVersionID and PRODUCT_INFO from regInfo.
                // ProjectApplicationRunner constructs the first product and
                // RegisterMain.getRegInfo checks the listed product scopes.
                String configuredProducts=element(productConfig,"SystemSoft","SoftVersionID");
                String configuredModes=element(productConfig,"SystemSoft","regInfo");
                if(!tokens(configuredProducts)||!tokens(configuredModes))
                    return configuredUnsupported(prefix,"YX305 构造产品或产品范围缺失、重复或形式未审核");
                products.addAll(Arrays.asList(configuredProducts.split(",")));
                modes.addAll(Arrays.asList(configuredModes.split(",")));
                selection="classpath 首个构造产品及 regInfo 产品范围";
            } else {
                String configuredProducts=element(productConfig,"SystemSoft","SoftVersionID");
                String configuredModes=element(productConfig,"SystemSoft","regInfo");
                if(!tokens(configuredProducts)||!tokens(configuredModes))
                    return configuredUnsupported(prefix,"构造产品或产品范围列表缺失、重复或形式未审核");
                products.addAll(Arrays.asList(configuredProducts.split(",")));
                modes.addAll(Arrays.asList(configuredModes.split(",")));modes.add(version);
                selection="实际元数据的首个构造产品及 regInfo/VersionID 产品集合";
            }
        }
        if(identity==null)identity=LicenseRecoverReadOnlyJavaMachineIdentity.current();
        Check observed=null;
        boolean strictTime=p.layout==Layout.YT_MAPPED_LOCAL_ENTRY||p.layout==Layout.YT_GENERIC_LOCAL_ENTRY
                ||p.layout==Layout.YT_CLOUD_PRIOR_LOCAL_ENTRY||p.layout==Layout.PT_LOCAL_ENTRY_STRICT;
        if(strictTime&&now==Long.MAX_VALUE)return configuredUnsupported(prefix,"当前时间超出可审核边界");
        // YT and current PT application gates use Calendar.after(now), stricter than the library's date check.
        long predicateNow=strictTime?now+1L:now;
        // Observe the first actual constructor candidate. Its local failure does not prove
        // its network/HASP fallbacks failed, so later constructor selection remains unknown.
        // A finite-write or unknown result must not be replaced by a later candidate's pass.
        String product=products.iterator().next();
        for(String mode:modes) {
                Check current=evaluator==null?checkLocal(record.bytes,product,mode,identity,predicateNow)
                        :evaluator.check(record.bytes,product,mode,identity,predicateNow);
                observed=current;
                if(current.nativePass&&current.productPass&&current.selected&&!current.writes) {
                    // The generic YT call is reached only after the earlier PaaS candidate fails.
                    // Its absence is a real input receipt, not an assumption about an omitted copy.
                    if(p.layout==Layout.YT_GENERIC_LOCAL_ENTRY&&s.inputs.get("data/system.json")!=null)
                        return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.SATISFIED,
                                prefix+selection+"的本地条件通过；但先行 data/system.json 产品候选存在，尚未证明其分派结果，整体入口仍待核");
                    if(p.layout==Layout.YT_CLOUD_PRIOR_LOCAL_ENTRY)
                        return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.SATISFIED,
                                prefix+selection+"的本地条件通过；"
                                +(s.inputs.get("data/registerProduct.txt")==null
                                    ?"当前本地产品映射缓存缺失；"
                                    :"当前本地产品映射缓存存在，但仅在云端请求返回空值时使用；")
                                +"先行云端产品映射及注册用户写回可改变实际分派，尚未证明通用候选被执行，整体入口仍待核");
                    return LicenseRecoverLicenseState.authorizationAcceptance(prefix
                            +"完整应用类、依赖及启动资源精确匹配；"+selection+"已定位；"
                            +"独立本地机器绑定、期限、无限计次、启动数值字段和产品范围通过，当前注册/产品入口接受；"
                            +"未执行厂商代码或消耗计次；不证明厂商签发、Patch 来源、全部业务或运行中缓存",
                            LicenseRecoverLicenseState.LocalCondition.SATISFIED);
                }
        }
        return LicenseRecoverLicenseState.localObservation(observed==null?LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED:observed.condition,
                prefix+selection+"已定位；"+(observed==null?"没有可审核本地结果":observed.reason)
                +"；这仅描述该本地分支，网络/HASP、产品后备和运行态仍未证明，整体授权待核");
    }
    private static LicenseRecoverLicenseState configuredUnsupported(String prefix,String reason) {
        return LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.UNSUPPORTED,
                prefix+reason+"；未推断整体授权失败");
    }
    private static boolean tokens(String value){return value!=null&&value.matches("[A-Za-z0-9._-]+(,[A-Za-z0-9._-]+)*");}
    /** Target legacy SystemInfo loops every direct SystemSoft child and keeps its last text. */
    private static String lastSystemSoftValue(Document d)throws MalformedConfig {
        Node selected=null;NodeList groups=d.getDocumentElement().getChildNodes();
        for(int i=0;i<groups.getLength();i++)if(groups.item(i) instanceof Element&&"SystemSoft".equals(groups.item(i).getNodeName())) {
            if(selected!=null)throw new MalformedConfig();selected=groups.item(i);
        }
        if(selected==null)return null;
        String value=null;NodeList children=selected.getChildNodes();
        for(int i=0;i<children.getLength();i++)if(children.item(i) instanceof Element) {
            Node child=children.item(i);NodeList nested=child.getChildNodes();
            for(int n=0;n<nested.getLength();n++)if(nested.item(n) instanceof Element)throw new MalformedConfig();
            value=child.getTextContent();
        }
        return value;
    }
    private static Check checkLocal(byte[] bytes,String product,String mode,LicenseRecoverReadOnlyJavaMachineIdentity.Identity identity,long now) {
        LicenseRecoverReadOnlyJavaLocalVerifier.LocalCheck result=
                LicenseRecoverReadOnlyJavaLocalVerifier.checkLocal(bytes,product,mode,identity,now);
        return new Check(result.condition,result.reason,result.nativeLocalPass,result.productPass,
                result.currentLocalSelected,result.writesRequired);
    }
    private static boolean token(String s){return s!=null&&s.matches("[A-Za-z0-9._-]+");}
    private static boolean valid(Profile p){return p!=null&&token(p.id)&&p.layout!=null&&p.anchor!=null
            &&p.anchor.matches("[A-Za-z0-9_$/]+\\.class")&&p.classCount>0&&p.libraryCount>0
            &&hashText(p.anchorHash)&&hashText(p.classes)&&hashText(p.libraries)&&hashText(p.wiring);}
    private static boolean hashText(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    private static Document xml(byte[] data)throws Exception {
        DocumentBuilderFactory f=DocumentBuilderFactory.newInstance();f.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
        f.setFeature("http://xml.org/sax/features/external-general-entities",false);f.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
        f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");f.setXIncludeAware(false);f.setExpandEntityReferences(false);
        javax.xml.parsers.DocumentBuilder b=f.newDocumentBuilder();b.setErrorHandler(new org.xml.sax.helpers.DefaultHandler());
        return b.parse(new ByteArrayInputStream(data));
    }
    private static final class MalformedConfig extends Exception { }
    private static String element(Document d,String section,String key)throws MalformedConfig {
        Node selected=null;NodeList sections=d.getDocumentElement().getChildNodes();
        for(int i=0;i<sections.getLength();i++)if(sections.item(i) instanceof Element&&section.equals(sections.item(i).getNodeName())){
            if(selected!=null)throw new MalformedConfig();selected=sections.item(i);}
        if(selected==null)return null;
        NodeList children=selected.getChildNodes();String out=null;boolean found=false;
        for(int i=0;i<children.getLength();i++){Node n=children.item(i);if(n instanceof Element&&key.equals(n.getNodeName())){
            if(found)throw new MalformedConfig();NodeList content=n.getChildNodes();
            for(int j=0;j<content.getLength();j++)if(content.item(j) instanceof Element)throw new MalformedConfig();
            out=n.getTextContent();found=true;}}
        return out;
    }
    private static Properties properties(byte[] bytes)throws IOException {
        Properties p=new Properties();p.load(new InputStreamReader(new ByteArrayInputStream(bytes),StandardCharsets.UTF_8));return p;
    }
    static final class Item {
        final String sha,identity;final byte[] bytes;
        Item(String sha,BasicFileAttributes a,byte[] bytes){this.sha=sha;this.bytes=bytes;
            identity=sha+":"+a.size()+":"+a.lastModifiedTime()+":"+a.fileKey();}
        Item(String sha,String identity,byte[] bytes){this.sha=sha;this.identity=identity;this.bytes=bytes;}
    }
    static final class Snapshot {
        final Map<String,Item> classes=new TreeMap<String,Item>(),libraries=new TreeMap<String,Item>(),wiring=new TreeMap<String,Item>(),inputs=new TreeMap<String,Item>();
        String identity(){StringBuilder b=new StringBuilder();for(Map<String,Item> group:Arrays.asList(classes,libraries,wiring,inputs))
            for(Map.Entry<String,Item> e:group.entrySet())b.append(e.getKey()).append('\0').append(e.getValue()==null?"missing":e.getValue().identity).append('\n');return sha(b.toString().getBytes(StandardCharsets.UTF_8));}
        Profile fixture(String id,String anchor,Layout layout){return new Profile(id,anchor,classes.get(anchor).sha,classes.size(),digest(classes),libraries.size(),digest(libraries),digest(wiring),layout);}
    }
    static Snapshot snapshot(Path input)throws IOException {return snapshot(input,false,false);}
    static Snapshot snapshot(Path input,boolean yx305Only)throws IOException {return snapshot(input,yx305Only,false);}
    static Snapshot snapshot(Path input,boolean yx305Only,boolean ytCloudOnly)throws IOException {
        Path root=input.toAbsolutePath().normalize(),classes=root.resolve("WEB-INF/classes"),lib=root.resolve("WEB-INF/lib");
        checkPath(root);checkPath(classes);checkPath(lib);Snapshot s=new Snapshot();
        try(java.util.stream.Stream<Path> tree=Files.walk(classes)) {
            Iterator<Path> files=tree.iterator();int count=0;
            while(files.hasNext()) {
                Path p=files.next();if(p.toString().contains(File.separator+".svn"+File.separator))continue;
                checkPath(p);if(Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS))continue;
                String rel=classes.relativize(p).toString().replace('\\','/'),lower=rel.toLowerCase(Locale.ROOT);
                if(lower.endsWith(".class")){if(++count>20000)throw new IOException("class-limit");s.classes.put(rel,read(p,true,false));}
                else if(!lower.equals("config.xml")&&!yx305BusinessData(lower,yx305Only)) {
                    Item resource=read(p,false,lower.endsWith(".properties"));
                    if(lower.endsWith(".properties")) {
                        resource=new Item(sha(bootstrapContent(resource.bytes)),resource.identity,null);
                    }
                    s.wiring.put("classes/"+rel,resource);
                }
            }
        }catch(java.io.UncheckedIOException e){throw e.getCause();}
        try(DirectoryStream<Path> jars=Files.newDirectoryStream(lib)) {
            for(Path p:jars)if(p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"))
                s.libraries.put(p.getFileName().toString(),read(p,false,false));
        }
        for(String rel:INPUTS)s.inputs.put(rel,optional(root.resolve(rel),false,true));
        if(ytCloudOnly)s.inputs.put("data/registerProduct.txt",
                optional(root.resolve("data/registerProduct.txt"),false,true));
        Item web=s.inputs.get("WEB-INF/web.xml");
        s.wiring.put("web/WEB-INF/web.xml",web==null?new Item(sha("absent".getBytes(StandardCharsets.UTF_8)),"missing",null):web);
        Item tomcatWeb=optional(root.resolve("WEB-INF/tomcat-web.xml"),false,false);
        if(tomcatWeb!=null)s.wiring.put("web/WEB-INF/tomcat-web.xml",tomcatWeb);
        Path meta=root.resolve("META-INF");
        if(Files.exists(meta,LinkOption.NOFOLLOW_LINKS))try(java.util.stream.Stream<Path> tree=Files.walk(meta)) {
            Iterator<Path> files=tree.iterator();int count=0;
            while(files.hasNext()) {
                Path p=files.next();checkPath(p);if(Files.isDirectory(p,LinkOption.NOFOLLOW_LINKS))continue;
                if(++count>20000)throw new IOException("resource-limit");
                s.wiring.put("META-INF/"+meta.relativize(p).toString().replace('\\','/'),read(p,false,false));
            }
        }
        return s;
    }
    /** Source-reviewed YX305 bootstrap never reads generated index or SQLite rows. */
    private static boolean yx305BusinessData(String lower,boolean yx305Only) {
        if(!yx305Only)return false;
        if(!(lower.startsWith("similarityindex/")||lower.startsWith("sqlite/")
                ||lower.startsWith("newsindex/")))return false;
        // Keep config and executable resources sealed even inside a business-data folder.
        return !(lower.endsWith(".properties")||lower.endsWith(".xml")
                ||lower.endsWith(".json")||lower.endsWith(".yml")
                ||lower.endsWith(".yaml")||lower.endsWith(".config")
                ||lower.endsWith(".jar")||lower.endsWith(".dll")
                ||lower.endsWith(".so")||lower.endsWith(".exe"));
    }
    private static final class Changed extends IOException { }
    private static final class LinkedInput extends IOException { }
    /** Preserve raw bootstrap bytes; exclude only simple, single-line datasource values. */
    private static byte[] bootstrapContent(byte[] bytes)throws IOException {
        StringBuilder out=new StringBuilder();boolean continued=false;
        for(String line:new String(bytes,StandardCharsets.ISO_8859_1).split("\\r\\n|\\r|\\n",-1)) {
            boolean excluded=false;
            for(String key:DB_VALUES)if(line.startsWith(key+"=")||line.startsWith(key+":")) {
                int slashes=0;for(int i=line.length()-1;i>=0&&line.charAt(i)=='\\';i--)slashes++;
                // If a credential spans lines, seal the entire raw resource. Never
                // discard text that may continue a preceding bootstrap property.
                if(continued||(slashes&1)!=0)return bytes;
                out.append(key).append("=<excluded-datasource-value>\n");excluded=true;break;
            }
            if(!excluded)out.append(line).append('\n');
            int slashes=0;for(int i=line.length()-1;i>=0&&line.charAt(i)=='\\';i--)slashes++;
            continued=(slashes&1)!=0;
        }
        return out.toString().getBytes(StandardCharsets.ISO_8859_1);
    }
    private static void checkPath(Path p)throws IOException {
        Path absolute=p.toAbsolutePath().normalize(),cursor=absolute.getRoot();
        for(Path part:absolute){cursor=cursor.resolve(part);BasicFileAttributes a=Files.readAttributes(cursor,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
            if(a.isSymbolicLink()||a.isOther())throw new LinkedInput();}
    }
    private static Item optional(Path p,boolean isClass,boolean keep)throws IOException {
        try{return read(p,isClass,keep);}catch(NoSuchFileException missing){return null;}
    }
    private static Item read(Path p,boolean isClass,boolean keep)throws IOException {
        checkPath(p);BasicFileAttributes before=Files.readAttributes(p,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        long limit=keep?4L*1024*1024:128L*1024*1024;
        if(!before.isRegularFile()||before.size()>limit)throw new IOException("unsupported-file");
        MessageDigest digest=md();ByteArrayOutputStream data=keep?new ByteArrayOutputStream():null;byte[] header=new byte[8];int headerSize=0;long size=0;
        try(InputStream in=Files.newInputStream(p,StandardOpenOption.READ,LinkOption.NOFOLLOW_LINKS)) {
            byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1){size+=n;if(size>limit)throw new IOException("file-limit");
                digest.update(buffer,0,n);if(data!=null)data.write(buffer,0,n);int h=Math.min(n,8-headerSize);if(h>0){System.arraycopy(buffer,0,header,headerSize,h);headerSize+=h;}}
        }
        BasicFileAttributes after=Files.readAttributes(p,BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
        if(before.size()!=after.size()||!before.lastModifiedTime().equals(after.lastModifiedTime())||!Objects.equals(before.fileKey(),after.fileKey()))throw new Changed();
        if(isClass&&(headerSize<8||(header[0]&255)!=202||(header[1]&255)!=254||(header[2]&255)!=186||(header[3]&255)!=190))throw new IOException("damaged-class");
        return new Item(hex(digest.digest()),after,data==null?null:data.toByteArray());
    }
    private static String digest(Map<String,Item> group){StringBuilder b=new StringBuilder();for(Map.Entry<String,Item> e:group.entrySet())
        b.append(e.getValue().sha).append("  ").append(e.getKey()).append('\n');return sha(b.toString().getBytes(StandardCharsets.UTF_8));}
    private static MessageDigest md(){try{return MessageDigest.getInstance("SHA-256");}catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}}
    private static String sha(byte[] bytes){return hex(md().digest(bytes));}
    private static String hex(byte[] bytes){StringBuilder out=new StringBuilder(bytes.length*2);for(byte b:bytes)
        out.append(Character.forDigit((b>>>4)&15,16)).append(Character.forDigit(b&15,16));return out.toString();}
}
