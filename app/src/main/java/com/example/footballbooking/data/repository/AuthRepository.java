package com.example.footballbooking.data.repository;

import androidx.lifecycle.MutableLiveData;

import com.example.footballbooking.data.model.User;
import com.example.footballbooking.security.SecureLocalStore;
import com.example.footballbooking.utils.Constants;
import com.example.footballbooking.utils.Resource;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.function.Consumer;

/**
 * AuthRepository — Single source of truth cho Authentication.
 */
public class AuthRepository {

    private final FirebaseAuth mAuth;
    private final FirebaseFirestore mDb;

    private static AuthRepository instance;

    private AuthRepository() {
        mAuth = FirebaseAuth.getInstance();
        mDb   = FirebaseFirestore.getInstance();
    }

    public static synchronized AuthRepository getInstance() {
        if (instance == null) {
            instance = new AuthRepository();
        }
        return instance;
    }

    // ==========================================================
    // ĐĂNG KÝ TÀI KHOẢN MỚI
    // ==========================================================

    public void register(String email, String password, String displayName,
                         String phone, MutableLiveData<Resource<User>> result) {
        result.setValue(Resource.loading(null));

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser == null) {
                        result.setValue(Resource.error("Lỗi không xác định khi tạo tài khoản", null));
                        return;
                    }

                    User newUser = new User(
                            firebaseUser.getUid(),
                            email,
                            displayName,
                            phone,
                            Constants.ROLE_CUSTOMER
                    );

                    saveUserToFirestore(newUser, result);
                })
                .addOnFailureListener(e ->
                        result.setValue(Resource.error(mapAuthError(e.getMessage()), null))
                );
    }

    // ==========================================================
    // ĐĂNG NHẬP
    // ==========================================================

    public void login(String email, String password,
                      MutableLiveData<Resource<User>> result) {
        result.setValue(Resource.loading(null));

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser == null) {
                        result.setValue(Resource.error("Lỗi đăng nhập", null));
                        return;
                    }
                    fetchUserFromFirestore(firebaseUser.getUid(), result);
                })
                .addOnFailureListener(e ->
                        result.setValue(Resource.error(mapAuthError(e.getMessage()), null))
                );
    }

    // ==========================================================
    // KIỂM TRA SESSION HIỆN TẠI
    // ==========================================================

    public void checkCurrentUser(MutableLiveData<Resource<User>> result) {
        FirebaseUser firebaseUser = mAuth.getCurrentUser();
        if (firebaseUser == null) {
            result.setValue(Resource.success(null));
            return;
        }
        result.setValue(Resource.loading(null));
        fetchUserFromFirestore(firebaseUser.getUid(), result);
    }

    // ==========================================================
    // ĐĂNG XUẤT
    // ==========================================================

    public void logout() {
        detachAllSingletonListeners();
        mAuth.signOut();
    }

    /**
     * Đăng xuất an toàn: ngắt toàn bộ listener realtime, xóa kho mã hóa AES-256-GCM cục bộ,
     * xóa WebView cookies/DOM storage (PayOS) và đăng xuất Firebase Auth.
     */
    public void logout(android.content.Context context, Runnable onComplete) {
        detachAllSingletonListeners();
        try {
            android.webkit.CookieManager.getInstance().removeAllCookies(null);
            android.webkit.CookieManager.getInstance().flush();
            android.webkit.WebStorage.getInstance().deleteAllData();
        } catch (Exception ignored) {
            // Best-effort WebView cleanup.
        }
        mAuth.signOut();
        if (context != null) {
            SecureLocalStore.getInstance(context).clearAllAsync(onComplete);
        } else if (onComplete != null) {
            onComplete.run();
        }
    }

    private void detachAllSingletonListeners() {
        AdminRepository.getInstance().detachAllBookingsListener();
        AdminRepository.getInstance().detachUsersListener();
        AdminRepository.getInstance().detachPitchesListener();
        OwnerRepository.getInstance().detachAll();
        BookingRepository.getInstance().detachBookingListListener();
        BookingRepository.getInstance().detachSlotsListener();
    }

    // ==========================================================
    // PRIVATE HELPERS
    // ==========================================================

    private void saveUserToFirestore(User user,
                                     MutableLiveData<Resource<User>> result) {
        mDb.collection(Constants.COL_USERS)
                .document(user.getUid())
                .set(user)
                .addOnSuccessListener(unused ->
                        result.setValue(Resource.success(user))
                )
                .addOnFailureListener(e ->
                        result.setValue(Resource.error(
                                "Tạo tài khoản thành công nhưng không lưu được thông tin: " + e.getMessage(),
                                null))
                );
    }

    private void fetchUserFromFirestore(String uid,
                                        MutableLiveData<Resource<User>> result) {
        FirebaseUser firebaseUser = mAuth.getCurrentUser();
        if (firebaseUser == null || !firebaseUser.getUid().equals(uid)) {
            result.setValue(Resource.error("Phiên đăng nhập đã thay đổi. Vui lòng đăng nhập lại.", null));
            return;
        }
        loadCurrentUserProfile(firebaseUser, result::setValue);
    }

    /** Đọc quyền từ server để không điều hướng theo hồ sơ cache đã cũ. */
    private void loadCurrentUserProfile(FirebaseUser firebaseUser,
                                        Consumer<Resource<User>> callback) {
        String uid = firebaseUser.getUid();
        DocumentReference userRef = mDb.collection(Constants.COL_USERS).document(uid);
        userRef.get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    if (!isCurrentUser(uid)) {
                        callback.accept(Resource.error("Phiên đăng nhập đã thay đổi.", null));
                        return;
                    }
                    if (snapshot.exists()) {
                        deliverUserProfile(uid, snapshot.toObject(User.class), callback);
                        return;
                    }

                    User fallback = new User(uid,
                            firebaseUser.getEmail() != null ? firebaseUser.getEmail() : "",
                            firebaseUser.getDisplayName() != null ? firebaseUser.getDisplayName() : "Khách hàng",
                            firebaseUser.getPhoneNumber() != null ? firebaseUser.getPhoneNumber() : "",
                            Constants.ROLE_CUSTOMER);
                    mDb.runTransaction(transaction -> {
                        com.google.firebase.firestore.DocumentSnapshot current = transaction.get(userRef);
                        if (current.exists()) {
                            return current.toObject(User.class);
                        }
                        transaction.set(userRef, fallback);
                        return fallback;
                    }).addOnSuccessListener(user -> deliverUserProfile(uid, user, callback))
                      .addOnFailureListener(e -> callback.accept(Resource.error(
                              "Không thể khôi phục hồ sơ. Vui lòng thử lại: " + e.getMessage(), null)));
                })
                .addOnFailureListener(e -> callback.accept(Resource.error(
                        "Không thể xác minh hồ sơ. Vui lòng kiểm tra kết nối: " + e.getMessage(), null)));
    }

    private boolean isCurrentUser(String uid) {
        FirebaseUser current = mAuth.getCurrentUser();
        return current != null && uid.equals(current.getUid());
    }

    private void deliverUserProfile(String uid, User user, Consumer<Resource<User>> callback) {
        if (!isCurrentUser(uid)) {
            callback.accept(Resource.error("Phiên đăng nhập đã thay đổi.", null));
        } else if (user == null) {
            callback.accept(Resource.error("Hồ sơ người dùng không hợp lệ.", null));
        } else if (Constants.STATUS_BLOCKED.equals(user.getStatus())) {
            logout();
            callback.accept(Resource.error("Tài khoản của bạn đã bị đình chỉ.", null));
        } else {
            user.setUid(uid);
            callback.accept(Resource.success(user));
        }
    }

    private String mapAuthError(String errorMessage) {
        if (errorMessage == null) return "Lỗi không xác định";
        if (errorMessage.contains("email address is already in use"))
            return "Email này đã được sử dụng";
        if (errorMessage.contains("badly formatted"))
            return "Email không đúng định dạng";
        if (errorMessage.contains("password is invalid") || errorMessage.contains("wrong-password"))
            return "Mật khẩu không chính xác";
        if (errorMessage.contains("no user record") || errorMessage.contains("user-not-found"))
            return "Tài khoản không tồn tại";
        if (errorMessage.contains("network"))
            return "Lỗi kết nối mạng";
        if (errorMessage.contains("too-many-requests"))
            return "Quá nhiều yêu cầu. Vui lòng thử lại sau";
        return "Đăng nhập thất bại. Vui lòng thử lại";
    }

    public void getCurrentUserProfile(
            java.util.function.Consumer<Resource<User>> callback) {
        FirebaseUser firebaseUser = mAuth.getCurrentUser();
        if (firebaseUser == null) {
            callback.accept(Resource.error("Chưa đăng nhập", null));
            return;
        }
        loadCurrentUserProfile(firebaseUser, callback);
    }

    public void registerOwner(String email, String password, String displayName,
                              String phoneNumber,
                              MutableLiveData<Resource<User>> result) {
        result.setValue(Resource.loading(null));
        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    FirebaseUser firebaseUser = authResult.getUser();
                    if (firebaseUser == null) {
                        result.setValue(Resource.error("Đăng ký thất bại", null));
                        return;
                    }
                    User owner = new User();
                    owner.setUid(firebaseUser.getUid());
                    owner.setEmail(email);
                    owner.setDisplayName(displayName);
                    owner.setPhoneNumber(phoneNumber);
                    owner.setRole(Constants.ROLE_OWNER_PENDING);
                    owner.setBankName(Constants.DEFAULT_OWNER_BANK_NAME);
                    owner.setBankAccountNumber(Constants.normalizeOwnerBankAccount(phoneNumber));

                    mDb.collection(Constants.COL_USERS)
                            .document(firebaseUser.getUid())
                            .set(owner)
                            .addOnSuccessListener(v -> result.setValue(Resource.success(owner)))
                            .addOnFailureListener(e -> result.setValue(
                                    Resource.error(e.getMessage(), null)));
                })
                .addOnFailureListener(e -> result.setValue(
                        Resource.error(mapAuthError(e.getMessage()), null)));
    }
}
