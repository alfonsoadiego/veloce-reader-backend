package com.veloce.reader.service;

import com.veloce.reader.domain.entity.UserSettings;
import com.veloce.reader.domain.model.OPDSFeed;
import com.veloce.reader.dto.request.OPDSConfigRequest;
import com.veloce.reader.dto.response.OPDSCatalogResponse;
import com.veloce.reader.dto.response.OPDSConfigResponse;
import com.veloce.reader.dto.response.OPDSEntryResponse;
import com.veloce.reader.exception.OPDSConnectionException;
import com.veloce.reader.exception.OPDSEntryNotFoundException;
import com.veloce.reader.exception.OPDSNotConfiguredException;
import com.veloce.reader.exception.OPDSParseException;
import com.veloce.reader.repository.UserSettingsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Service for OPDS catalog operations using Spring WebClient.
 * Parses OPDS Atom feeds and provides catalog browsing and search capabilities.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OPDSClientService {

    private final LibraryService libraryService;
    private final EbookConversionService ebookConversionService;
    private final com.veloce.reader.repository.BookRepository bookRepository;

    private static final String ATOM_NS = "http://www.w3.org/2005/Atom";
    private static final String OPDS_NS = "http://opds-spec.org/2010/catalog";
    private static final String OPENSEARCH_NS = "http://a9.com/-/spec/opensearch/1.1/";
    private static final String DC_NS = "http://purl.org/dc/terms/";

    private static final String REL_ACQUISITION = "http://opds-spec.org/acquisition";
    private static final String REL_IMAGE = "http://opds-spec.org/image";
    private static final String REL_THUMBNAIL = "http://opds-spec.org/image/thumbnail";
    private static final String REL_SEARCH = "search";
    private static final String REL_NEXT = "next";
    private static final String REL_PREVIOUS = "previous";
    private static final String REL_FIRST = "first";
    private static final String REL_LAST = "last";
    private static final String REL_SELF = "self";
    private static final String REL_SUBSECTION = "subsection";

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    private final UserSettingsRepository userSettingsRepository;
    private final WebClient.Builder webClientBuilder;


    @Transactional
    public OPDSConfigResponse configure(OPDSConfigRequest request, String userId) {
        log.info("Configuring OPDS server: {}", request.getUrl());

        // Test connection first
        boolean connectionSuccess = false;
        String connectionError = null;

        try {
            connectionSuccess = testConnection(request.getUrl(), request.getUsername(), request.getPassword());
        } catch (Exception e) {
            connectionError = e.getMessage();
            log.warn("Failed to connect to OPDS server: {}", e.getMessage());
        }

        // Save configuration regardless of connection test
        UserSettings settings = userSettingsRepository.getOrCreateSettings(userId);
        settings.setOpdsUrl(normalizeUrl(request.getUrl()));
        settings.setOpdsUsername(request.getUsername());
        settings.setOpdsPassword(request.getPassword());
        settings.setOpdsServerName(request.getServerName() != null ? request.getServerName() : extractServerName(request.getUrl()));
        settings.setOpdsEnabled(connectionSuccess);

        if (connectionSuccess) {
            settings.setOpdsLastSync(Instant.now());
        }

        userSettingsRepository.save(settings);

        return OPDSConfigResponse.builder()
                .configured(connectionSuccess)
                .url(settings.getOpdsUrl())
                .serverName(settings.getOpdsServerName())
                .authConfigured(settings.getOpdsUsername() != null && !settings.getOpdsUsername().isEmpty())
                .username(settings.getOpdsUsername())
                .lastSync(settings.getOpdsLastSync())
                .connectionSuccessful(connectionSuccess)
                .connectionError(connectionError)
                .build();
    }


    public OPDSConfigResponse getConfiguration(String userId) {
        Optional<UserSettings> settingsOpt = userSettingsRepository.findByUserId(userId);

        if (settingsOpt.isEmpty() || settingsOpt.get().getOpdsUrl() == null) {
            return OPDSConfigResponse.builder()
                    .configured(false)
                    .build();
        }

        UserSettings settings = settingsOpt.get();
        return OPDSConfigResponse.builder()
                .configured(settings.getOpdsEnabled() != null && settings.getOpdsEnabled())
                .url(settings.getOpdsUrl())
                .serverName(settings.getOpdsServerName())
                .authConfigured(settings.getOpdsUsername() != null && !settings.getOpdsUsername().isEmpty())
                .username(settings.getOpdsUsername())
                .lastSync(settings.getOpdsLastSync())
                .build();
    }


    public OPDSCatalogResponse getCatalog(String userId) {
        return getCatalog(null, userId);
    }


    public OPDSCatalogResponse getCatalog(String path, String userId) {
        UserSettings settings = getSettingsOrThrow(userId);
        String url = buildUrl(settings.getOpdsUrl(), path);

        log.debug("Fetching OPDS catalog from: {}", url);

        String feedXml = fetchFeed(url, settings.getOpdsUsername(), settings.getOpdsPassword());
        OPDSFeed feed = parseFeed(feedXml, url);

        OPDSCatalogResponse response = convertToCatalogResponse(feed, settings.getOpdsServerName(), userId);

        // If this is a navigation-only feed (no books, only subcatalogs), auto-navigate to books
        if (path == null && response.getEntries().isEmpty() && !response.getSubCatalogs().isEmpty()) {
            log.info("Root feed is navigation-only, auto-navigating to find books");
            return autoNavigateToBooks(settings, response.getSubCatalogs(), userId);
        }

        return response;
    }

    /**
     * Auto-navigates through subcatalogs to find actual books.
     * Prioritizes feeds that likely contain books (alphabetical, recent, etc.)
     */
    private OPDSCatalogResponse autoNavigateToBooks(UserSettings settings, List<OPDSCatalogResponse.OPDSSubCatalog> subCatalogs, String userId) {
        // Priority order for finding books
        List<String> priorityPaths = List.of(
            "/opds/books",      // Alphabetical books (most common)
            "/opds/new",        // Recently added
            "/opds/hot",        // Popular
            "/opds/discover"    // Random
        );

        // Try priority paths first
        for (String priorityPath : priorityPaths) {
            Optional<OPDSCatalogResponse.OPDSSubCatalog> match = subCatalogs.stream()
                .filter(sc -> sc.getHref() != null && sc.getHref().contains(priorityPath.substring(priorityPath.lastIndexOf('/') + 1)))
                .findFirst();

            if (match.isPresent()) {
                try {
                    String subUrl = resolveUrl(settings.getOpdsUrl(), match.get().getHref());
                    log.info("Auto-navigating to: {} ({})", match.get().getTitle(), subUrl);

                    String feedXml = fetchFeed(subUrl, settings.getOpdsUsername(), settings.getOpdsPassword());
                    OPDSFeed feed = parseFeed(feedXml, subUrl);
                    OPDSCatalogResponse response = convertToCatalogResponse(feed, settings.getOpdsServerName(), userId);

                    if (!response.getEntries().isEmpty()) {
                        log.info("Found {} books in {}", response.getEntries().size(), match.get().getTitle());
                        return response;
                    }
                } catch (Exception e) {
                    log.warn("Failed to fetch subcatalog {}: {}", match.get().getHref(), e.getMessage());
                }
            }
        }

        // Fallback: try the first subcatalog with an href
        for (OPDSCatalogResponse.OPDSSubCatalog subCatalog : subCatalogs) {
            if (subCatalog.getHref() != null) {
                try {
                    String subUrl = resolveUrl(settings.getOpdsUrl(), subCatalog.getHref());
                    log.info("Trying subcatalog: {} ({})", subCatalog.getTitle(), subUrl);

                    String feedXml = fetchFeed(subUrl, settings.getOpdsUsername(), settings.getOpdsPassword());
                    OPDSFeed feed = parseFeed(feedXml, subUrl);
                    OPDSCatalogResponse response = convertToCatalogResponse(feed, settings.getOpdsServerName(), userId);

                    if (!response.getEntries().isEmpty()) {
                        log.info("Found {} books in {}", response.getEntries().size(), subCatalog.getTitle());
                        return response;
                    }
                } catch (Exception e) {
                    log.warn("Failed to fetch subcatalog {}: {}", subCatalog.getHref(), e.getMessage());
                }
            }
        }

        // Return empty response if no books found
        log.warn("Could not find any books in OPDS catalog subcatalogs");
        return OPDSCatalogResponse.builder()
                .title("No books found")
                .serverName(settings.getOpdsServerName())
                .totalEntries(0)
                .entries(List.of())
                .subCatalogs(subCatalogs)
                .build();
    }


    public OPDSCatalogResponse search(String query, String userId) {
        UserSettings settings = getSettingsOrThrow(userId);

        // Try to find search link from the root catalog
        String rootXml = fetchFeed(settings.getOpdsUrl(), settings.getOpdsUsername(), settings.getOpdsPassword());
        OPDSFeed rootFeed = parseFeed(rootXml, settings.getOpdsUrl());

        String searchUrl = findSearchUrl(rootFeed, query);
        if (searchUrl == null) {
            // Fallback: try common search paths
            searchUrl = settings.getOpdsUrl() + "/search?query=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
        } else {
            // Resolve relative URL against base URL
            searchUrl = resolveUrl(settings.getOpdsUrl(), searchUrl);
        }

        log.debug("Searching OPDS catalog: {} with query: {}", searchUrl, query);

        String feedXml = fetchFeed(searchUrl, settings.getOpdsUsername(), settings.getOpdsPassword());
        OPDSFeed feed = parseFeed(feedXml, searchUrl);

        return convertToCatalogResponse(feed, settings.getOpdsServerName(), userId);
    }


    public OPDSEntryResponse getEntry(String entryId, String userId) {
        UserSettings settings = getSettingsOrThrow(userId);

        // First try to find in the main catalog
        OPDSCatalogResponse catalog = getCatalog(userId);

        Optional<OPDSEntryResponse> found = catalog.getEntries().stream()
                .filter(entry -> entryId.equals(entry.getId()))
                .findFirst();

        if (found.isPresent()) {
            return found.get();
        }

        // If not found, follow pagination links to search all pages
        String nextPageUrl = catalog.getNavigation() != null ? catalog.getNavigation().getNext() : null;
        int maxPages = 50; // Limit to prevent infinite loops
        int pageCount = 0;

        while (nextPageUrl != null && pageCount < maxPages) {
            pageCount++;
            log.debug("Searching for entry {} in page {} ({})", entryId, pageCount + 1, nextPageUrl);

            try {
                String resolvedUrl = resolveUrl(settings.getOpdsUrl(), nextPageUrl);
                String feedXml = fetchFeed(resolvedUrl, settings.getOpdsUsername(), settings.getOpdsPassword());
                OPDSFeed feed = parseFeed(feedXml, resolvedUrl);
                OPDSCatalogResponse pageResponse = convertToCatalogResponse(feed, settings.getOpdsServerName(), userId);

                found = pageResponse.getEntries().stream()
                        .filter(entry -> entryId.equals(entry.getId()))
                        .findFirst();

                if (found.isPresent()) {
                    log.info("Found entry {} on page {}", entryId, pageCount + 1);
                    return found.get();
                }

                nextPageUrl = pageResponse.getNavigation() != null ? pageResponse.getNavigation().getNext() : null;
            } catch (Exception e) {
                log.warn("Error fetching page {}: {}", nextPageUrl, e.getMessage());
                break;
            }
        }

        // If still not found after all pages, throw exception
        log.warn("Entry {} not found after searching {} pages", entryId, pageCount + 1);
        throw new OPDSEntryNotFoundException(entryId);
    }


    public String importBook(String entryId, String userId) {
        UserSettings settings = getSettingsOrThrow(userId);

        OPDSEntryResponse entry = getEntry(entryId, userId);

        // 1. Try EPUB link first (native format, no conversion needed)
        Optional<OPDSEntryResponse.OPDSLink> epubLinkOpt = entry.getDownloadLinks().stream()
                .filter(link -> link.getType() != null && link.getType().contains("epub"))
                .findFirst();

        // 2. If no EPUB, try convertible formats (MOBI, AZW, AZW3, etc.)
        Optional<OPDSEntryResponse.OPDSLink> convertibleLinkOpt = Optional.empty();
        if (epubLinkOpt.isEmpty()) {
            convertibleLinkOpt = entry.getDownloadLinks().stream()
                    .filter(link -> link.getType() != null && ebookConversionService.canConvert(link.getType()))
                    .findFirst();
        }

        if (epubLinkOpt.isEmpty() && convertibleLinkOpt.isEmpty()) {
            String availableTypes = entry.getDownloadLinks().stream()
                    .map(OPDSEntryResponse.OPDSLink::getType)
                    .filter(Objects::nonNull)
                    .collect(Collectors.joining(", "));
            String msg = "No compatible download format found for entry: " + entryId;
            if (!availableTypes.isEmpty()) {
                msg += ". Available formats: " + availableTypes;
                if (!ebookConversionService.isAvailable()) {
                    msg += ". Install Calibre to enable MOBI/AZW conversion.";
                }
            }
            throw new OPDSEntryNotFoundException(msg, entryId);
        }

        byte[] epubData;

        if (epubLinkOpt.isPresent()) {
            // Direct EPUB download
            OPDSEntryResponse.OPDSLink epubLink = epubLinkOpt.get();
            log.info("Importing EPUB from OPDS: {} - {}", entry.getTitle(), epubLink.getHref());
            epubData = downloadFile(
                    resolveUrl(settings.getOpdsUrl(), epubLink.getHref()),
                    settings.getOpdsUsername(),
                    settings.getOpdsPassword()
            );
        } else {
            // Download non-EPUB format and convert
            OPDSEntryResponse.OPDSLink sourceLink = convertibleLinkOpt.get();
            String sourceType = sourceLink.getType();
            String extension = EbookConversionService.extensionForMimeType(sourceType);
            String sourceFilename = entry.getTitle().replaceAll("[^a-zA-Z0-9.-]", "_") + extension;

            log.info("Importing {} from OPDS (will convert to EPUB): {} - {}",
                    sourceType, entry.getTitle(), sourceLink.getHref());

            byte[] sourceData = downloadFile(
                    resolveUrl(settings.getOpdsUrl(), sourceLink.getHref()),
                    settings.getOpdsUsername(),
                    settings.getOpdsPassword()
            );

            log.info("Downloaded {} ({} bytes), converting to EPUB...", sourceFilename, sourceData.length);
            epubData = ebookConversionService.convertToEpub(sourceData, sourceFilename);
            log.info("Conversion complete: {} → EPUB ({} bytes)", sourceFilename, epubData.length);
        }

        // Download cover image if available
        byte[] coverData = null;
        String coverUrl = entry.getCoverUrl() != null ? entry.getCoverUrl() : entry.getThumbnailUrl();
        if (coverUrl != null && !coverUrl.isBlank()) {
            try {
                coverData = downloadFile(
                        resolveUrl(settings.getOpdsUrl(), coverUrl),
                        settings.getOpdsUsername(),
                        settings.getOpdsPassword()
                );
                log.debug("Downloaded cover image: {} bytes from {}", coverData.length, coverUrl);
            } catch (Exception e) {
                log.warn("Failed to download cover from {}: {}", coverUrl, e.getMessage());
                // Continue without cover - will use embedded cover or default
            }
        }

        // Import using LibraryService with OPDS entry ID for tracking
        String filename = entry.getTitle().replaceAll("[^a-zA-Z0-9.-]", "_") + ".epub";
        var bookResponse = libraryService.importBook(epubData, filename, coverData, entryId, userId);

        return bookResponse.getId();
    }


    public boolean testConnection(String url, String username, String password) {
        log.debug("Testing OPDS connection to: {}", url);

        try {
            String feedXml = fetchFeed(normalizeUrl(url), username, password);
            OPDSFeed feed = parseFeed(feedXml, url);

            // If we got here and parsed successfully, connection works
            log.info("OPDS connection test successful: {} entries found", feed.getEntries().size());
            return true;
        } catch (Exception e) {
            log.warn("OPDS connection test failed for {}: {}", url, e.getMessage());
            throw new OPDSConnectionException("Connection test failed: " + e.getMessage(), url, e);
        }
    }


    @Transactional
    public void clearConfiguration(String userId) {
        Optional<UserSettings> settingsOpt = userSettingsRepository.findByUserId(userId);
        if (settingsOpt.isPresent()) {
            UserSettings settings = settingsOpt.get();
            settings.setOpdsUrl(null);
            settings.setOpdsUsername(null);
            settings.setOpdsPassword(null);
            settings.setOpdsServerName(null);
            settings.setOpdsEnabled(false);
            settings.setOpdsLastSync(null);
            userSettingsRepository.save(settings);
        }
    }

    /**
     * Fetch a cover image from the OPDS server.
     * Handles authentication and URL resolution.
     *
     * @param coverUrl The cover URL (relative or absolute)
     * @return The cover image bytes
     */
    public byte[] fetchCover(String coverUrl, String userId) {
        UserSettings settings = getSettingsOrThrow(userId);
        String resolvedUrl = resolveUrl(settings.getOpdsUrl(), coverUrl);
        log.debug("Fetching cover from: {}", resolvedUrl);
        return downloadFile(resolvedUrl, settings.getOpdsUsername(), settings.getOpdsPassword());
    }

    // ============ Private Helper Methods ============

    private UserSettings getSettingsOrThrow(String userId) {
        Optional<UserSettings> settingsOpt = userSettingsRepository.findByUserId(userId);
        if (settingsOpt.isEmpty() || settingsOpt.get().getOpdsUrl() == null) {
            throw new OPDSNotConfiguredException();
        }
        return settingsOpt.get();
    }

    private String fetchFeed(String url, String username, String password) {
        log.trace("Fetching feed from: {}", url);

        WebClient client = buildWebClient(username, password);

        try {
            return client.get()
                    .uri(url)
                    .accept(MediaType.APPLICATION_XML, MediaType.APPLICATION_ATOM_XML, MediaType.TEXT_XML)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, response -> {
                        throw new OPDSConnectionException(
                                "Server returned error: " + response.statusCode(),
                                url,
                                response.statusCode().value()
                        );
                    })
                    .bodyToMono(String.class)
                    .timeout(TIMEOUT)
                    .block();
        } catch (WebClientResponseException e) {
            throw new OPDSConnectionException(
                    "Failed to fetch OPDS feed: " + e.getMessage(),
                    url,
                    e.getStatusCode().value()
            );
        } catch (Exception e) {
            if (e instanceof OPDSConnectionException) {
                throw e;
            }
            throw new OPDSConnectionException("Failed to fetch OPDS feed: " + e.getMessage(), url, e);
        }
    }

    private byte[] downloadFile(String url, String username, String password) {
        log.trace("Downloading file from: {}", url);

        WebClient client = buildWebClient(username, password);

        try {
            return client.get()
                    .uri(url)
                    .retrieve()
                    .bodyToMono(byte[].class)
                    .timeout(TIMEOUT.multipliedBy(3)) // Allow more time for downloads
                    .block();
        } catch (Exception e) {
            throw new OPDSConnectionException("Failed to download file: " + e.getMessage(), url, e);
        }
    }

    private WebClient buildWebClient(String username, String password) {
        WebClient.Builder builder = webClientBuilder.clone();

        if (username != null && !username.isEmpty() && password != null) {
            String auth = username + ":" + password;
            String encodedAuth = Base64.getEncoder().encodeToString(auth.getBytes(StandardCharsets.UTF_8));
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + encodedAuth);
        }

        return builder
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(16 * 1024 * 1024)) // 16MB max
                .build();
    }

    private OPDSFeed parseFeed(String xml, String feedUrl) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            // Security: Disable external entities
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);

            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new InputSource(new StringReader(xml)));

            Element root = doc.getDocumentElement();

            OPDSFeed.OPDSFeedBuilder feedBuilder = OPDSFeed.builder()
                    .id(getElementText(root, "id"))
                    .title(getElementText(root, "title"))
                    .subtitle(getElementText(root, "subtitle"))
                    .updated(parseInstant(getElementText(root, "updated")))
                    .author(getElementText(root, "author", "name"));

            // Parse OpenSearch elements for pagination
            feedBuilder.totalResults(parseInteger(getElementTextNS(root, OPENSEARCH_NS, "totalResults")));
            feedBuilder.itemsPerPage(parseInteger(getElementTextNS(root, OPENSEARCH_NS, "itemsPerPage")));
            feedBuilder.startIndex(parseInteger(getElementTextNS(root, OPENSEARCH_NS, "startIndex")));

            // Parse feed-level links
            List<OPDSFeed.OPDSLink> feedLinks = parseLinks(root);
            feedBuilder.links(feedLinks);

            // Parse entries
            List<OPDSFeed.OPDSEntry> entries = parseEntries(root);
            feedBuilder.entries(entries);

            return feedBuilder.build();

        } catch (OPDSParseException e) {
            throw e;
        } catch (Exception e) {
            throw new OPDSParseException("Failed to parse OPDS feed: " + e.getMessage(), feedUrl, e);
        }
    }

    private List<OPDSFeed.OPDSEntry> parseEntries(Element root) {
        List<OPDSFeed.OPDSEntry> entries = new ArrayList<>();
        NodeList entryNodes = root.getElementsByTagNameNS(ATOM_NS, "entry");

        // Fallback to non-namespaced
        if (entryNodes.getLength() == 0) {
            entryNodes = root.getElementsByTagName("entry");
        }

        for (int i = 0; i < entryNodes.getLength(); i++) {
            Node node = entryNodes.item(i);
            if (node instanceof Element entryElement) {
                entries.add(parseEntry(entryElement));
            }
        }

        return entries;
    }

    private OPDSFeed.OPDSEntry parseEntry(Element entryElement) {
        OPDSFeed.OPDSEntry.OPDSEntryBuilder builder = OPDSFeed.OPDSEntry.builder()
                .id(getElementText(entryElement, "id"))
                .title(getElementText(entryElement, "title"))
                .updated(parseInstant(getElementText(entryElement, "updated")))
                .published(parseInstant(getElementText(entryElement, "published")))
                .summary(getElementText(entryElement, "summary"))
                .content(getElementText(entryElement, "content"));

        // Parse authors
        List<String> authors = new ArrayList<>();
        NodeList authorNodes = entryElement.getElementsByTagName("author");
        for (int i = 0; i < authorNodes.getLength(); i++) {
            Node node = authorNodes.item(i);
            if (node instanceof Element authorElement) {
                String name = getElementText(authorElement, "name");
                if (name != null && !name.isEmpty()) {
                    authors.add(name);
                }
            }
        }
        builder.authors(authors);

        // Parse DC elements (Dublin Core)
        builder.language(getElementTextNS(entryElement, DC_NS, "language"));
        builder.publisher(getElementTextNS(entryElement, DC_NS, "publisher"));

        // Parse categories
        List<String> categories = new ArrayList<>();
        NodeList categoryNodes = entryElement.getElementsByTagName("category");
        for (int i = 0; i < categoryNodes.getLength(); i++) {
            Node node = categoryNodes.item(i);
            if (node instanceof Element catElement) {
                String term = catElement.getAttribute("term");
                String label = catElement.getAttribute("label");
                categories.add(label != null && !label.isEmpty() ? label : term);
            }
        }
        builder.categories(categories);

        // Parse links
        List<OPDSFeed.OPDSLink> links = parseLinks(entryElement);
        builder.links(links);

        // Determine if this is a navigation entry (not a book)
        // Navigation entries have links to other catalogs, not acquisition links
        boolean hasAcquisitionLink = links.stream()
                .anyMatch(link -> link.getRel() != null && link.getRel().startsWith(REL_ACQUISITION));
        boolean hasCatalogLink = links.stream()
                .anyMatch(link -> REL_SUBSECTION.equals(link.getRel()) ||
                        (link.getType() != null && (link.getType().contains("navigation") ||
                         link.getType().contains("opds-catalog"))));

        // It's navigation if it has catalog links but no acquisition links
        boolean isNavigation = hasCatalogLink && !hasAcquisitionLink;
        builder.isNavigation(isNavigation);

        return builder.build();
    }

    private List<OPDSFeed.OPDSLink> parseLinks(Element element) {
        List<OPDSFeed.OPDSLink> links = new ArrayList<>();
        NodeList linkNodes = element.getElementsByTagName("link");

        for (int i = 0; i < linkNodes.getLength(); i++) {
            Node node = linkNodes.item(i);
            if (node instanceof Element linkElement && node.getParentNode().equals(element)) {
                OPDSFeed.OPDSLink link = OPDSFeed.OPDSLink.builder()
                        .href(linkElement.getAttribute("href"))
                        .rel(linkElement.getAttribute("rel"))
                        .type(linkElement.getAttribute("type"))
                        .title(linkElement.getAttribute("title"))
                        .build();

                // Parse OPDS-specific attributes
                String countStr = linkElement.getAttributeNS(OPDS_NS, "count");
                if (countStr != null && !countStr.isEmpty()) {
                    link.setCount(parseInteger(countStr));
                }

                links.add(link);
            }
        }

        return links;
    }

    private OPDSCatalogResponse convertToCatalogResponse(OPDSFeed feed, String serverName, String userId) {
        List<OPDSEntryResponse> entries = feed.getEntries().stream()
                .filter(entry -> !entry.isNavigation())
                .map(entry -> convertToEntryResponse(entry, userId))
                .collect(Collectors.toList());

        List<OPDSCatalogResponse.OPDSSubCatalog> subCatalogs = feed.getEntries().stream()
                .filter(OPDSFeed.OPDSEntry::isNavigation)
                .map(this::convertToSubCatalog)
                .collect(Collectors.toList());

        // Build navigation links
        OPDSCatalogResponse.OPDSNavigationLinks navigation = OPDSCatalogResponse.OPDSNavigationLinks.builder()
                .self(findLinkHref(feed.getLinks(), REL_SELF))
                .next(findLinkHref(feed.getLinks(), REL_NEXT))
                .previous(findLinkHref(feed.getLinks(), REL_PREVIOUS))
                .first(findLinkHref(feed.getLinks(), REL_FIRST))
                .last(findLinkHref(feed.getLinks(), REL_LAST))
                .search(findLinkHref(feed.getLinks(), REL_SEARCH))
                .build();

        return OPDSCatalogResponse.builder()
                .title(feed.getTitle())
                .id(feed.getId())
                .serverName(serverName)
                .totalEntries(entries.size())
                .entries(entries)
                .navigation(navigation)
                .subCatalogs(subCatalogs)
                .build();
    }

    private OPDSEntryResponse convertToEntryResponse(OPDSFeed.OPDSEntry entry, String userId) {
        List<OPDSEntryResponse.OPDSLink> downloadLinks = entry.getLinks().stream()
                .filter(link -> link.getRel() != null && link.getRel().startsWith(REL_ACQUISITION))
                .map(link -> OPDSEntryResponse.OPDSLink.builder()
                        .href(link.getHref())
                        .type(link.getType())
                        .rel(link.getRel())
                        .title(link.getTitle())
                        .build())
                .collect(Collectors.toList());

        // Try multiple methods to find cover URL
        String coverUrl = findCoverUrl(entry.getLinks());
        String thumbnailUrl = findThumbnailUrl(entry.getLinks());

        // Log for debugging
        if (coverUrl == null && thumbnailUrl == null) {
            log.debug("No cover found for entry '{}'. Links: {}", entry.getTitle(),
                entry.getLinks().stream().map(l -> l.getRel() + " -> " + l.getType()).collect(Collectors.joining(", ")));
        }

        // Check if this entry has already been imported to local library
        boolean inLibrary = false;
        String localBookId = null;
        var existingBook = bookRepository.findByOpdsEntryIdAndUserId(entry.getId(), userId);
        if (existingBook.isPresent()) {
            inLibrary = true;
            localBookId = existingBook.get().getId();
        }

        return OPDSEntryResponse.builder()
                .id(entry.getId())
                .title(entry.getTitle())
                .authors(entry.getAuthors())
                .summary(entry.getSummary() != null ? entry.getSummary() : entry.getContent())
                .language(entry.getLanguage())
                .publisher(entry.getPublisher())
                .published(entry.getPublished())
                .updated(entry.getUpdated())
                .categories(entry.getCategories())
                .coverUrl(coverUrl)
                .thumbnailUrl(thumbnailUrl != null ? thumbnailUrl : coverUrl)
                .downloadLinks(downloadLinks)
                .inLibrary(inLibrary)
                .localBookId(localBookId)
                .build();
    }

    private OPDSCatalogResponse.OPDSSubCatalog convertToSubCatalog(OPDSFeed.OPDSEntry entry) {
        String href = entry.getLinks().stream()
                .filter(link -> REL_SUBSECTION.equals(link.getRel()) ||
                        (link.getType() != null && link.getType().contains("navigation")))
                .map(OPDSFeed.OPDSLink::getHref)
                .findFirst()
                .orElse(null);

        return OPDSCatalogResponse.OPDSSubCatalog.builder()
                .id(entry.getId())
                .title(entry.getTitle())
                .href(href)
                .build();
    }

    private String findLinkHref(List<OPDSFeed.OPDSLink> links, String rel) {
        return links.stream()
                .filter(link -> rel.equals(link.getRel()) ||
                        (link.getRel() != null && link.getRel().contains(rel)))
                .map(OPDSFeed.OPDSLink::getHref)
                .findFirst()
                .orElse(null);
    }

    /**
     * Find cover URL using multiple detection methods.
     * Supports standard OPDS rel, Calibre-web patterns, and image mime types.
     */
    private String findCoverUrl(List<OPDSFeed.OPDSLink> links) {
        // 1. Standard OPDS image rel
        String coverUrl = findLinkHref(links, REL_IMAGE);
        if (coverUrl != null) {
            return coverUrl;
        }

        // 2. Look for links with image mime type (Calibre-web often uses this)
        coverUrl = links.stream()
                .filter(link -> link.getType() != null &&
                        (link.getType().startsWith("image/") ||
                         link.getType().contains("image")))
                .filter(link -> link.getRel() == null || !link.getRel().contains("thumbnail"))
                .map(OPDSFeed.OPDSLink::getHref)
                .findFirst()
                .orElse(null);
        if (coverUrl != null) {
            return coverUrl;
        }

        // 3. Look for common cover URL patterns in href
        coverUrl = links.stream()
                .filter(link -> link.getHref() != null &&
                        (link.getHref().contains("/cover") ||
                         link.getHref().contains("/image") ||
                         link.getHref().matches(".*\\.(jpg|jpeg|png|gif|webp)$")))
                .map(OPDSFeed.OPDSLink::getHref)
                .findFirst()
                .orElse(null);

        return coverUrl;
    }

    /**
     * Find thumbnail URL using multiple detection methods.
     */
    private String findThumbnailUrl(List<OPDSFeed.OPDSLink> links) {
        // 1. Standard OPDS thumbnail rel
        String thumbnailUrl = findLinkHref(links, REL_THUMBNAIL);
        if (thumbnailUrl != null) {
            return thumbnailUrl;
        }

        // 2. Look for thumbnail patterns
        thumbnailUrl = links.stream()
                .filter(link -> (link.getRel() != null && link.getRel().contains("thumbnail")) ||
                        (link.getHref() != null && link.getHref().contains("thumb")))
                .map(OPDSFeed.OPDSLink::getHref)
                .findFirst()
                .orElse(null);

        return thumbnailUrl;
    }

    private String findSearchUrl(OPDSFeed feed, String query) {
        String searchTemplate = findLinkHref(feed.getLinks(), REL_SEARCH);
        if (searchTemplate != null) {
            // OpenSearch templates use {searchTerms} as placeholder
            if (searchTemplate.contains("{searchTerms}")) {
                return searchTemplate.replace("{searchTerms}", URLEncoder.encode(query, StandardCharsets.UTF_8));
            }
            // Some servers use simple query param
            if (searchTemplate.contains("?")) {
                return searchTemplate + "&q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
            }
            return searchTemplate + "?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8);
        }
        return null;
    }

    private String getElementText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() > 0) {
            // Only get direct children
            for (int i = 0; i < nodes.getLength(); i++) {
                Node node = nodes.item(i);
                if (node.getParentNode().equals(parent)) {
                    return node.getTextContent().trim();
                }
            }
        }
        return null;
    }

    private String getElementText(Element parent, String tagName, String childTagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        if (nodes.getLength() > 0) {
            for (int i = 0; i < nodes.getLength(); i++) {
                Node node = nodes.item(i);
                if (node instanceof Element && node.getParentNode().equals(parent)) {
                    return getElementText((Element) node, childTagName);
                }
            }
        }
        return null;
    }

    private String getElementTextNS(Element parent, String namespace, String tagName) {
        NodeList nodes = parent.getElementsByTagNameNS(namespace, tagName);
        if (nodes.getLength() > 0) {
            return nodes.item(0).getTextContent().trim();
        }
        return null;
    }

    private Instant parseInstant(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) {
            return null;
        }
        try {
            return Instant.parse(dateStr);
        } catch (Exception e) {
            log.trace("Failed to parse date: {}", dateStr);
            return null;
        }
    }

    private Integer parseInteger(String str) {
        if (str == null || str.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(str.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String normalizeUrl(String url) {
        if (url == null) {
            return null;
        }
        // Remove trailing slash
        url = url.trim();
        while (url.endsWith("/")) {
            url = url.substring(0, url.length() - 1);
        }
        return url;
    }

    private String buildUrl(String baseUrl, String path) {
        if (path == null || path.isEmpty()) {
            return baseUrl;
        }
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path;
        }
        return baseUrl + (path.startsWith("/") ? path : "/" + path);
    }

    private String resolveUrl(String baseUrl, String href) {
        if (href == null) {
            return null;
        }
        if (href.startsWith("http://") || href.startsWith("https://")) {
            return href;
        }
        try {
            URI base = URI.create(baseUrl);
            return base.resolve(href).toString();
        } catch (Exception e) {
            return baseUrl + (href.startsWith("/") ? href : "/" + href);
        }
    }

    private String extractServerName(String url) {
        try {
            URI uri = URI.create(url);
            return uri.getHost();
        } catch (Exception e) {
            return url;
        }
    }
}
