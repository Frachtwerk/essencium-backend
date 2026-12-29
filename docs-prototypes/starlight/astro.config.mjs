// Prototype: Essencium docs on Astro Starlight (https://starlight.astro.build)
import starlight from '@astrojs/starlight'
import { defineConfig } from 'astro/config'

export default defineConfig({
  site: 'https://frachtwerk.github.io',
  base: '/essencium-backend',
  integrations: [
    starlight({
      title: 'Essencium Docs',
      logo: { src: './src/assets/logotype_400x100px.svg', replacesTitle: true },
      favicon: '/favicon.ico',
      social: [
        {
          icon: 'github',
          label: 'GitHub',
          href: 'https://github.com/Frachtwerk/essencium-backend',
        },
      ],
      editLink: {
        baseUrl: 'https://github.com/Frachtwerk/essencium-backend/edit/main/docs/',
      },
      sidebar: [
        { label: 'Introduction', link: '/' },
        {
          label: 'Architecture',
          items: [
            {
              label: 'Components',
              items: ['architecture/components/security'],
            },
          ],
        },
        {
          label: 'Development Guide',
          items: [
            {
              label: 'Getting Started',
              items: [
                {
                  label: 'Configuration',
                  items: [
                    'devguide/started/configuration',
                    'devguide/started/configuration/variables',
                  ],
                },
              ],
            },
            'devguide/testing',
          ],
        },
        {
          label: 'Migration',
          link: 'https://github.com/Frachtwerk/essencium-backend/blob/main/MIGRATION.md',
          attrs: { target: '_blank' },
        },
        {
          label: 'Changelog',
          link: 'https://github.com/Frachtwerk/essencium-backend/blob/main/CHANGELOG.md',
          attrs: { target: '_blank' },
        },
      ],
    }),
  ],
})
