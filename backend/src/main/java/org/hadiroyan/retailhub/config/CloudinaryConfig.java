package org.hadiroyan.retailhub.config;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import com.aayushatharva.brotli4j.Brotli4jLoader;
import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;

@ApplicationScoped
public class CloudinaryConfig {

    private static final Logger LOG = Logger.getLogger(CloudinaryConfig.class);

    @ConfigProperty(name = "cloudinary.cloud-name")
    String cloudName;

    @ConfigProperty(name = "cloudinary.api-key")
    String apiKey;

    @ConfigProperty(name = "cloudinary.api-secret")
    String apiSecret;

    @Produces
    @ApplicationScoped
    public Cloudinary cloudinary() {
        // The HTTP client asks for Brotli responses but does not load the native library that reads them.
        // Without the library uploads fail, but image URLs still work, so do not stop here
        if (!Brotli4jLoader.isAvailable()) {
            LOG.warnf("action=BROTLI_UNAVAILABLE error=%s", Brotli4jLoader.getUnavailabilityCause());
        }
        return new Cloudinary(ObjectUtils.asMap(
            "cloud_name", cloudName,
            "api_key", apiKey,
            "api_secret", apiSecret,
            "secure", true
        ));
    }
}
