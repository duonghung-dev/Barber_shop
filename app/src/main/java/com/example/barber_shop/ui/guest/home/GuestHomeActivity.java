
package com.example.barber_shop.ui.guest.home;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.barber_shop.R;
import com.example.barber_shop.data.remote.dto.response.BarberResponse;
import com.example.barber_shop.data.remote.dto.response.BranchResponse;
import com.example.barber_shop.data.remote.dto.response.ServiceResponse;
import com.example.barber_shop.data.repository.BarberRepository;
import com.example.barber_shop.data.repository.BranchRepository;
import com.example.barber_shop.data.repository.ServiceRepository;
import com.example.barber_shop.ui.auth.login.LoginActivity;
import com.example.barber_shop.ui.guest.barber.BarberDetailActivity;
import com.example.barber_shop.ui.guest.barber.BarberListActivity;
import com.example.barber_shop.ui.guest.branch.BranchListActivity;
import com.example.barber_shop.ui.guest.search.SearchActivity;
import com.example.barber_shop.ui.guest.service.ServiceDetailActivity;
import com.example.barber_shop.ui.guest.service.ServiceListActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GuestHomeActivity extends AppCompatActivity {

    private static final int MAX_FEATURED_SERVICES = 3;
    private static final int MAX_FEATURED_BARBERS = 2;

    private static final int[] SERVICE_CARD_IDS = {
            R.id.itemServiceHaircut,
            R.id.itemServiceShave,
            R.id.itemServiceWash
    };

    private static final int[] BARBER_CARD_IDS = {
            R.id.cardBarberOne,
            R.id.cardBarberTwo
    };

    private BottomNavigationView guestBottomNav;
    private TextView txtBranchDescription;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_guest_home);

        setupWindowInsets();
        initViews();
        setupListeners();
        setupBottomNavigation();
        loadGuestHomeData();
    }

    private void setupWindowInsets() {
        View root = findViewById(R.id.guestRoot);

        if (root == null) {
            return;
        }

        ViewCompat.setOnApplyWindowInsetsListener(
                root,
                (view, windowInsets) -> {

                    Insets insets = windowInsets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    view.setPadding(
                            insets.left,
                            insets.top,
                            insets.right,
                            insets.bottom
                    );

                    return windowInsets;
                }
        );
    }

    private void initViews() {
        guestBottomNav = findViewById(
                R.id.guestBottomNav
        );

        View cardBranches = findViewById(
                R.id.cardBranches
        );

        txtBranchDescription = findTextViewByText(
                cardBranches,
                "Xem địa chỉ và thông tin chi nhánh"
        );
    }

    private void setupListeners() {
        findViewById(R.id.btnOpenLogin)
                .setOnClickListener(v -> openLogin());

        findViewById(R.id.cardSearch)
                .setOnClickListener(v -> openSearch());

        findViewById(R.id.btnExploreServices)
                .setOnClickListener(v -> openServiceList());

        findViewById(R.id.txtSeeAllServices)
                .setOnClickListener(v -> openServiceList());

        findViewById(R.id.cardBranches)
                .setOnClickListener(v -> openBranchList());

        findViewById(R.id.txtSeeAllBarbers)
                .setOnClickListener(v -> openBarberList());
    }

    private void setupBottomNavigation() {
        if (guestBottomNav == null) {
            return;
        }

        guestBottomNav.setSelectedItemId(
                R.id.navGuestHome
        );

        guestBottomNav.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.navGuestHome) {
                return true;
            }

            if (itemId == R.id.navGuestBranches) {
                openBranchList();
                return false;
            }

            if (itemId == R.id.navGuestServices) {
                openServiceList();
                return false;
            }

            if (itemId == R.id.navGuestAccount) {
                openLogin();
                return false;
            }

            return false;
        });
    }

    private void loadGuestHomeData() {
        loadPublicServices();
        loadPublicBranches();
        loadPublicBarbers();
    }

    private void loadPublicServices() {
        showServiceLoading();

        ServiceRepository.getPublicServices(
                new ServiceRepository.PublicServicesCallback() {

                    @Override
                    public void onSuccess(
                            List<ServiceResponse> services
                    ) {
                        runOnUiThread(() -> {
                            if (!canUpdateUi()) {
                                return;
                            }

                            showPublicServices(services);
                        });
                    }

                    @Override
                    public void onError(String message) {
                        runOnUiThread(() -> {
                            if (!canUpdateUi()) {
                                return;
                            }

                            showServiceError();
                        });
                    }
                }
        );
    }

    private void showServiceLoading() {
        for (int i = 0; i < SERVICE_CARD_IDS.length; i++) {
            View card = findViewById(
                    SERVICE_CARD_IDS[i]
            );

            if (card == null) {
                continue;
            }

            if (i == 0) {
                card.setVisibility(View.VISIBLE);

                setServiceCardContent(
                        card,
                        "…",
                        "Đang tải dịch vụ",
                        "Vui lòng đợi"
                );

                card.setOnClickListener(null);
                card.setEnabled(false);
            } else {
                card.setVisibility(View.GONE);
            }
        }
    }

    private void showPublicServices(
            List<ServiceResponse> services
    ) {
        List<ServiceResponse> validServices =
                new ArrayList<>();

        if (services != null) {
            for (ServiceResponse service : services) {
                if (service != null
                        && service.isActive()
                        && !isBlank(service.getId())
                        && !isBlank(service.getName())) {

                    validServices.add(service);
                }
            }
        }

        if (validServices.isEmpty()) {
            showEmptyServices();
            return;
        }

        for (int i = 0; i < SERVICE_CARD_IDS.length; i++) {
            View card = findViewById(
                    SERVICE_CARD_IDS[i]
            );

            if (card == null) {
                continue;
            }

            if (i >= validServices.size()
                    || i >= MAX_FEATURED_SERVICES) {
                card.setVisibility(View.GONE);
                continue;
            }

            ServiceResponse service =
                    validServices.get(i);

            bindServiceCard(card, service);
        }
    }

    private void bindServiceCard(
            View card,
            ServiceResponse service
    ) {
        card.setVisibility(View.VISIBLE);

        setServiceCardContent(
                card,
                "✂",
                service.getName(),
                "Xem chi tiết"
        );

        String serviceId = service.getId();

        card.setContentDescription(
                "Xem dịch vụ " + service.getName()
        );

        card.setEnabled(true);

        card.setOnClickListener(
                v -> openServiceDetail(serviceId)
        );
    }

    private void showEmptyServices() {
        showServiceMessage(
                "—",
                "Chưa có dịch vụ",
                "Chưa có dữ liệu",
                false
        );
    }

    private void showServiceError() {
        showServiceMessage(
                "!",
                "Không tải được dịch vụ",
                "Chạm để thử lại",
                true
        );
    }

    private void showServiceMessage(
            String icon,
            String title,
            String subtitle,
            boolean canRetry
    ) {
        for (int i = 0; i < SERVICE_CARD_IDS.length; i++) {
            View card = findViewById(
                    SERVICE_CARD_IDS[i]
            );

            if (card == null) {
                continue;
            }

            if (i == 0) {
                card.setVisibility(View.VISIBLE);

                setServiceCardContent(
                        card,
                        icon,
                        title,
                        subtitle
                );

                card.setEnabled(canRetry);

                card.setOnClickListener(
                        canRetry
                                ? v -> loadPublicServices()
                                : null
                );
            } else {
                card.setVisibility(View.GONE);
            }
        }
    }

    private void setServiceCardContent(
            View card,
            String icon,
            String name,
            String subtitle
    ) {
        TextView txtIcon = card.findViewById(
                R.id.txtServiceIcon
        );

        TextView txtName = card.findViewById(
                R.id.txtServiceName
        );

        if (txtIcon != null) {
            txtIcon.setText(icon);
        }

        if (txtName != null) {
            txtName.setText(name);
        }

        setCardSubtitle(card, subtitle);
    }

    private void loadPublicBranches() {
        setBranchDescription(
                "Đang tải dữ liệu chi nhánh..."
        );

        BranchRepository.getPublicBranches(
                new BranchRepository.PublicBranchesCallback() {

                    @Override
                    public void onSuccess(
                            List<BranchResponse> branches
                    ) {
                        runOnUiThread(() -> {
                            if (!canUpdateUi()) {
                                return;
                            }

                            int activeCount = 0;

                            if (branches != null) {
                                for (BranchResponse branch : branches) {
                                    if (branch != null
                                            && branch.isActive()
                                            && !isBlank(branch.getId())) {
                                        activeCount++;
                                    }
                                }
                            }

                            if (activeCount == 0) {
                                setBranchDescription(
                                        "Hiện chưa có chi nhánh hoạt động"
                                );
                            } else {
                                setBranchDescription(
                                        "Hiện có "
                                                + activeCount
                                                + " chi nhánh đang hoạt động"
                                );
                            }
                        });
                    }

                    @Override
                    public void onError(String message) {
                        runOnUiThread(() -> {
                            if (!canUpdateUi()) {
                                return;
                            }

                            setBranchDescription(
                                    "Chưa tải được thông tin chi nhánh"
                            );
                        });
                    }
                }
        );
    }

    private void setBranchDescription(String text) {
        if (txtBranchDescription != null) {
            txtBranchDescription.setText(text);
        }
    }

    private void loadPublicBarbers() {
        showBarberLoading();

        BarberRepository.getPublicBarbers(
                new BarberRepository.PublicBarbersCallback() {

                    @Override
                    public void onSuccess(
                            List<BarberResponse> barbers
                    ) {
                        runOnUiThread(() -> {
                            if (!canUpdateUi()) {
                                return;
                            }

                            showPublicBarbers(barbers);
                        });
                    }

                    @Override
                    public void onError(String message) {
                        runOnUiThread(() -> {
                            if (!canUpdateUi()) {
                                return;
                            }

                            showBarberError();
                        });
                    }
                }
        );
    }

    private void showBarberLoading() {
        for (int i = 0; i < BARBER_CARD_IDS.length; i++) {
            View card = findViewById(
                    BARBER_CARD_IDS[i]
            );

            if (card == null) {
                continue;
            }

            if (i == 0) {
                card.setVisibility(View.VISIBLE);

                setBarberCardContent(
                        i,
                        "…",
                        "Đang tải...",
                        "Vui lòng đợi"
                );

                card.setEnabled(false);
                card.setOnClickListener(null);
            } else {
                card.setVisibility(View.GONE);
            }
        }
    }

    private void showPublicBarbers(
            List<BarberResponse> barbers
    ) {
        List<BarberResponse> validBarbers =
                new ArrayList<>();

        if (barbers != null) {
            for (BarberResponse barber : barbers) {
                if (barber != null
                        && barber.isActive()
                        && !isBlank(barber.getId())
                        && !isBlank(barber.getName())) {

                    validBarbers.add(barber);
                }
            }
        }

        if (validBarbers.isEmpty()) {
            showBarberMessage(
                    "—",
                    "Chưa có Barber",
                    "Chưa có dữ liệu",
                    false
            );
            return;
        }

        for (int i = 0; i < BARBER_CARD_IDS.length; i++) {
            View card = findViewById(
                    BARBER_CARD_IDS[i]
            );

            if (card == null) {
                continue;
            }

            if (i >= validBarbers.size()
                    || i >= MAX_FEATURED_BARBERS) {
                card.setVisibility(View.GONE);
                continue;
            }

            BarberResponse barber = validBarbers.get(i);

            String barberName = barber.getName();

            String avatar = getBarberInitial(
                    barberName
            );

            setBarberCardContent(
                    i,
                    avatar,
                    barberName,
                    "Xem chi tiết"
            );

            String barberId = barber.getId();

            card.setVisibility(View.VISIBLE);
            card.setEnabled(true);

            card.setContentDescription(
                    "Xem Barber " + barberName
            );

            card.setOnClickListener(
                    v -> openBarberDetail(barberId)
            );
        }
    }

    private void showBarberError() {
        showBarberMessage(
                "!",
                "Không tải được Barber",
                "Chạm để thử lại",
                true
        );
    }

    private void showBarberMessage(
            String avatar,
            String name,
            String subtitle,
            boolean canRetry
    ) {
        for (int i = 0; i < BARBER_CARD_IDS.length; i++) {
            View card = findViewById(
                    BARBER_CARD_IDS[i]
            );

            if (card == null) {
                continue;
            }

            if (i == 0) {
                setBarberCardContent(
                        i,
                        avatar,
                        name,
                        subtitle
                );

                card.setVisibility(View.VISIBLE);
                card.setEnabled(canRetry);

                card.setOnClickListener(
                        canRetry
                                ? v -> loadPublicBarbers()
                                : null
                );
            } else {
                card.setVisibility(View.GONE);
            }
        }
    }

    private void setBarberCardContent(
            int index,
            String avatar,
            String name,
            String subtitle
    ) {
        if (index < 0
                || index >= BARBER_CARD_IDS.length) {
            return;
        }

        View card = findViewById(
                BARBER_CARD_IDS[index]
        );

        if (card == null) {
            return;
        }

        int avatarId = index == 0
                ? R.id.txtBarberOneAvatar
                : R.id.txtBarberTwoAvatar;

        int nameId = index == 0
                ? R.id.txtBarberOneName
                : R.id.txtBarberTwoName;

        TextView txtAvatar = card.findViewById(
                avatarId
        );

        TextView txtName = card.findViewById(
                nameId
        );

        if (txtAvatar != null) {
            txtAvatar.setText(avatar);
        }

        if (txtName != null) {
            txtName.setText(name);
        }

        setCardSubtitle(card, subtitle);
    }

    private String getBarberInitial(String name) {
        if (isBlank(name)) {
            return "B";
        }

        String normalized = name.trim();

        String[] words = normalized.split("\\s+");

        String lastWord = words[words.length - 1];

        if (lastWord.isEmpty()) {
            return "B";
        }

        return lastWord.substring(0, 1)
                .toUpperCase(Locale.ROOT);
    }

    private void setCardSubtitle(
            View card,
            String subtitle
    ) {
        if (!(card instanceof ViewGroup)) {
            return;
        }

        ViewGroup cardGroup = (ViewGroup) card;

        if (cardGroup.getChildCount() == 0) {
            return;
        }

        View content = cardGroup.getChildAt(0);

        if (!(content instanceof ViewGroup)) {
            return;
        }

        ViewGroup contentGroup = (ViewGroup) content;

        if (contentGroup.getChildCount() < 3) {
            return;
        }

        View subtitleView = contentGroup.getChildAt(2);

        if (subtitleView instanceof TextView) {
            ((TextView) subtitleView).setText(
                    subtitle
            );
        }
    }

    private TextView findTextViewByText(
            View root,
            String targetText
    ) {
        if (root == null) {
            return null;
        }

        if (root instanceof TextView) {
            TextView textView = (TextView) root;

            if (targetText.contentEquals(
                    textView.getText()
            )) {
                return textView;
            }
        }

        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;

            for (int i = 0; i < group.getChildCount(); i++) {
                TextView result = findTextViewByText(
                        group.getChildAt(i),
                        targetText
                );

                if (result != null) {
                    return result;
                }
            }
        }

        return null;
    }

    private boolean isBlank(String value) {
        return value == null
                || value.trim().isEmpty();
    }

    private boolean canUpdateUi() {
        return !isFinishing()
                && !isDestroyed();
    }

    private void openLogin() {
        Intent intent = new Intent(
                GuestHomeActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        startActivity(intent);
        finish();
    }

    private void openBranchList() {
        Intent intent = new Intent(
                GuestHomeActivity.this,
                BranchListActivity.class
        );

        startActivity(intent);
    }

    private void openServiceList() {
        Intent intent = new Intent(
                GuestHomeActivity.this,
                ServiceListActivity.class
        );

        startActivity(intent);
    }

    private void openServiceDetail(String serviceId) {
        if (isBlank(serviceId)) {
            return;
        }

        Intent intent = new Intent(
                GuestHomeActivity.this,
                ServiceDetailActivity.class
        );

        intent.putExtra(
                ServiceDetailActivity.EXTRA_SERVICE_ID,
                serviceId
        );

        startActivity(intent);
    }

    private void openBarberList() {
        Intent intent = new Intent(
                GuestHomeActivity.this,
                BarberListActivity.class
        );

        startActivity(intent);
    }

    private void openBarberDetail(String barberId) {
        if (isBlank(barberId)) {
            return;
        }

        Intent intent = new Intent(
                GuestHomeActivity.this,
                BarberDetailActivity.class
        );

        intent.putExtra(
                BarberDetailActivity.EXTRA_BARBER_ID,
                barberId
        );

        startActivity(intent);
    }

    private void openSearch() {
        Intent intent = new Intent(
                GuestHomeActivity.this,
                SearchActivity.class
        );

        startActivity(intent);
    }

    private void showComingSoon(String feature) {
        Toast.makeText(
                this,
                feature + " sẽ được triển khai ở bước tiếp theo.",
                Toast.LENGTH_SHORT
        ).show();
    }
}
