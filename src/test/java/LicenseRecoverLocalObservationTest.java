public final class LicenseRecoverLocalObservationTest {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args) {
        for(LicenseRecoverLicenseState.LocalCondition local:LicenseRecoverLicenseState.LocalCondition.values()) {
            if(local==LicenseRecoverLicenseState.LocalCondition.NOT_CHECKED)continue;
            LicenseRecoverLicenseState s=LicenseRecoverLicenseState.localObservation(local,"synthetic audited local fact");
            check(s.authorization==LicenseRecoverLicenseState.Authorization.UNVERIFIED,"local result cannot prove global invalid");
            check(s.acceptance==LicenseRecoverLicenseState.Acceptance.UNVERIFIED,"local observation preserves whole-entry evidence scope");
            LicenseRecoverLicenseState.VisualStatus expected=local==LicenseRecoverLicenseState.LocalCondition.NO_RECORD
                    ?LicenseRecoverLicenseState.VisualStatus.NO_LOCAL_RECORD
                    :local==LicenseRecoverLicenseState.LocalCondition.SATISFIED||local==LicenseRecoverLicenseState.LocalCondition.SATISFIED_EXCEPT_MACHINE
                    ?LicenseRecoverLicenseState.VisualStatus.LOCAL_EVIDENCE_ONLY:LicenseRecoverLicenseState.VisualStatus.UNVERIFIED;
            check(s.visualStatus()==expected,"local evidence uses the requested visual category");
            check(!"未验证".equals(s.display()),"specific local reason visible in primary status");
            check(LicenseRecoverLicenseState.visualStatus(s.display())==s.visualStatus(),"typed and table labels agree");
            if(expected==LicenseRecoverLicenseState.VisualStatus.LOCAL_EVIDENCE_ONLY)
                check(!s.selectedByDefault()&&s.display().contains("入口待核")&&!"授权可用".equals(s.display()),
                        "a local finding stays clear of batch recovery by default without claiming the website entry is usable");
            LicenseRecoverLicenseState merged=LicenseRecoverLicenseState.combineLocalObservation(s,
                    LicenseRecoverLicenseState.codeComparison(false,"synthetic original comparison"));
            check(merged.localCondition==local&&merged.codeIntegrity==LicenseRecoverLicenseState.CodeIntegrity.CONFIRMED_ORIGINAL,
                    "both local and original evidence remain traceable");
        }
        LicenseRecoverLicenseState pass=LicenseRecoverLicenseState.authorizationAcceptance("complete synthetic entry proof",
                LicenseRecoverLicenseState.LocalCondition.SATISFIED);
        check(pass.acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_USABLE,"complete proof may accept");
        check(LicenseRecoverLicenseState.combineAcceptance(pass,LicenseRecoverLicenseState.unverified("no code baseline"))
                .localCondition==LicenseRecoverLicenseState.LocalCondition.SATISFIED,"accepted local dimension retained");
        boolean rejected=false;
        try{LicenseRecoverLicenseState.authorizationAcceptance("bad proof",LicenseRecoverLicenseState.LocalCondition.MACHINE_MISMATCH);}
        catch(IllegalArgumentException expected){rejected=true;}
        check(rejected,"a failed local condition cannot be accepted");
        LicenseRecoverLicenseState fullReject=LicenseRecoverLicenseState.authorizationRejection("complete synthetic no-fallback rejection proof",
                LicenseRecoverLicenseState.LocalCondition.PRODUCT_MISMATCH);
        check(fullReject.acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_REJECTED,"complete entry rejection separate from local observations");
        check(fullReject.authorization==LicenseRecoverLicenseState.Authorization.UNVERIFIED,"independent rejection is not literal native execution");
        check(fullReject.visualStatus()==LicenseRecoverLicenseState.VisualStatus.AUTHORIZATION_REJECTED,"complete rejection has its own category");
        check(LicenseRecoverLicenseState.visualStatus(fullReject.display())==fullReject.visualStatus(),"rejection table label agrees");
        check(LicenseRecoverLicenseState.combineAcceptance(fullReject,LicenseRecoverLicenseState.unverified("no provenance baseline"))
                .acceptance==LicenseRecoverLicenseState.Acceptance.VERIFIED_REJECTED,"complete rejection survives code evidence merge");
        check(LicenseRecoverLicenseState.combineLocalObservation(
                LicenseRecoverLicenseState.localObservation(LicenseRecoverLicenseState.LocalCondition.NO_RECORD,"no record"),
                LicenseRecoverLicenseState.scanError("read failed")).isScanError(),"scan errors retain priority");
        System.out.println("PASS: specific local observations never masquerade as global activation or rejection");
    }
}
