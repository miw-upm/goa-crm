package es.upm.api.configurations;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile({"dev", "test"})
public class DatabaseSeederDev {
}
