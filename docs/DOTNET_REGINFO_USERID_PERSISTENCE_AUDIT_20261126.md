# Proposed narrow RegeditInfo.UserID persistence fix (2026-11-26)

## Evidence
- Exact source binary ITMC.Regedit.dll SHA256: 222df2d024efb4b30510af9bf5f552646e4e2f75ea9b3795daa7a279d8a6f725.
- Its RegeditMain.set_UserID writes WebSerUserID to site-root config.xml; this does NOT populate RegeditInfo.UserID.
- Its native DoRegistry creates a RegeditInfo object and serializes it without an explicit set_UserID. Its independent network path does call RegeditInfo.set_UserID.
- Certain website functionality examines RegeditInfo.UserID and checks for the limited known identities. This static observation does not certify a real deployed authorization.

## Proposed repair
After a successful native DoRegistry only, and only for this exact hash-pinned uppercase DLL:
1. Snapshot and durable-backup the target registration files, regardless of optional backup setting.
2. Read the fresh generated regName, decrypt the existing vendor-format envelope with the product-specific local key already implemented in LicenseRecover.
3. Verify the six-character wrapper, matching ProName, selected RegStr token, nonempty RegID, and a single UserID JSON member.
4. Fill UserID only when currently null or empty, preserving the rest of the native JSON and its original six-character wrappers byte-for-byte. Already matching fwq is a no-op. Another nonempty UserID, unrecognized structure, and inconsistent products or versions fail closed.
5. Encrypt, write, read back, and complete existing native registration and website validation. On any exception, the coordinator restores original snapshots.

No vendor DLLs are rewritten. Lowercase VM-protected chains, unrelated uppercase builds, and DS01xx Legacy paths are deliberately excluded until their actual record formats have been independently validated.

## Testing and limitations
Synthetic regression tests cover field-preserving round trip, idempotency, wrong product, wrong version, duplicate UserID, empty RegID, and nonempty mismatching identity.
This is a draft for source/CI validation and a backed-up real authorized test deployment. A subsequent user-provided site-root ZIP contains a YX030107 config.xml with regType=1 and a decryptable native RegInfo envelope (product YX0302, selected RegStr token present, 14 fields). A local, in-memory decoder found UserID=null; decode/replace/encode round trip changed only that field, preserving the remaining 13, and maintained the 752-character encrypted record length. The private original ciphertext, machine identifier and original XML have NOT been committed.

The coordinator also re-reads regName after vendor CheckReInfo / website validation, failing and rolling back if the persisted UserID was cleared. A backed-up IIS business-function test is still necessary; static and offline format checks do not establish complete acceptance.

## YX030101 regression / 2026-12-10

The YX030101 uppercase `ITMC.Regedit.dll` uses SHA-256
`dad19a5a7227e2869e4b1c9afea31a203feec8199f5d2f570a9f97dafd0a8932` in the audited compatibility matrix.
The December 9 log selected that uppercase chain but did not emit `[dotnet-reginfo]`.
The coordinator now enables the existing post-DoRegistry UserID reconciliation for precisely
this DLL hash combined with ProName=YX0301 and SoftVersionID=YX030101.
All existing format validation, rollback, native verification and post-verification identity
checks remain in place; other YX0301 DLL versions do not inherit the exception.

A synthetic YX030101 encryption round-trip regression is added. The real DLL's newly
generated record must still satisfy schema checks. Static and synthetic tests are
not evidence of successful live IIS business-function acceptance.
