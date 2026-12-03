package backend.demo.entity;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "subscription_plans")
public class SubscriptionPlan {

    @Id
    @Column(length = 40)
    private String id;

    @Column(nullable = false, length = 60)
    private String name;

    @Column(nullable = false, length = 30)
    private String price;

    @Column(nullable = false)
    private int priceAmount;

    @Column(nullable = false, length = 30)
    private String period;

    @Column(nullable = false, length = 60)
    private String quality;

    @Column(nullable = false, length = 60)
    private String devices;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "subscription_plan_features", joinColumns = @JoinColumn(name = "plan_id"))
    @OrderColumn(name = "feature_order")
    @Column(name = "feature_text", nullable = false, length = 100)
    private List<String> features = new ArrayList<>();

    @Column(nullable = false, length = 80)
    private String color;

    @Column(nullable = false)
    private boolean highlight = false;

    @Column(length = 60)
    private String badge;

    @Column(nullable = false)
    private int sortOrder = 0;

    @Column
    private Integer quarterlyPriceAmount;

    @Column
    private Integer yearlyPriceAmount;

    @Column(length = 20)
    private String maxVideoQuality = "1080p";

    @Column(nullable = false, columnDefinition = "integer default 1")
    private int maxScreens = 1;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean adsFree = false;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean downloadsAllowed = false;

    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean active = true;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPrice() {
        return price;
    }

    public void setPrice(String price) {
        this.price = price;
    }

    public int getPriceAmount() {
        return priceAmount;
    }

    public void setPriceAmount(int priceAmount) {
        this.priceAmount = priceAmount;
    }

    public String getPeriod() {
        return period;
    }

    public void setPeriod(String period) {
        this.period = period;
    }

    public String getQuality() {
        return quality;
    }

    public void setQuality(String quality) {
        this.quality = quality;
    }

    public String getDevices() {
        return devices;
    }

    public void setDevices(String devices) {
        this.devices = devices;
    }

    public List<String> getFeatures() {
        return features;
    }

    public void setFeatures(List<String> features) {
        this.features = features != null ? new ArrayList<>(features) : new ArrayList<>();
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public boolean isHighlight() {
        return highlight;
    }

    public void setHighlight(boolean highlight) {
        this.highlight = highlight;
    }

    public String getBadge() {
        return badge;
    }

    public void setBadge(String badge) {
        this.badge = badge;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Integer getQuarterlyPriceAmount() {
        return quarterlyPriceAmount;
    }

    public void setQuarterlyPriceAmount(Integer quarterlyPriceAmount) {
        this.quarterlyPriceAmount = quarterlyPriceAmount;
    }

    public Integer getYearlyPriceAmount() {
        return yearlyPriceAmount;
    }

    public void setYearlyPriceAmount(Integer yearlyPriceAmount) {
        this.yearlyPriceAmount = yearlyPriceAmount;
    }

    public String getMaxVideoQuality() {
        return maxVideoQuality;
    }

    public void setMaxVideoQuality(String maxVideoQuality) {
        this.maxVideoQuality = maxVideoQuality;
    }

    public int getMaxScreens() {
        return maxScreens;
    }

    public void setMaxScreens(int maxScreens) {
        this.maxScreens = maxScreens;
    }

    public boolean isAdsFree() {
        return adsFree;
    }

    public void setAdsFree(boolean adsFree) {
        this.adsFree = adsFree;
    }

    public boolean isDownloadsAllowed() {
        return downloadsAllowed;
    }

    public void setDownloadsAllowed(boolean downloadsAllowed) {
        this.downloadsAllowed = downloadsAllowed;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
