(ns bluegenes.components.search.filters
  (:require [re-frame.core :refer [dispatch subscribe]]
            [clojure.string :as str]))

(defn facet-path->human
  "Takes a facet keyword path and converts it to a readable format.
  (E.g. `:organism.shortName` => `Organism`
        `:Category`           => `Category`)"
  [path]
  (-> path
      name
      (str/split #"\.")
      first
      (str/capitalize)))

(defn facet-filters
  "One button per value of a facet. Clicking the active value removes the filter."
  [facet]
  (let [active-filters @(subscribe [:search/active-filters])
        filters        @(subscribe [:search/facet facet])
        category?      (= "Category" (name facet))
        organism?      (str/starts-with? (name facet) "organism")]
    [:section.facet
     [:h2.facet-title (facet-path->human facet)]
     (into [:ul.facet-values]
           (for [[filter-name amount] filters
                 :let [active? (= (get active-filters facet) filter-name)]]
             ^{:key filter-name}
             [:li
              [:button.facet-value
               {:type "button"
                :class (when active? "active")
                :aria-pressed active?
                :on-click #(dispatch (if active?
                                       [:search/remove-active-filter facet]
                                       [:search/set-active-filter facet filter-name]))}
               (when category?
                 [:span.type-dot {:class (str "type-" (name filter-name))}])
               [(if organism? :em.facet-name :span.facet-name) filter-name]
               [:span.facet-count amount]]]))]))

(defn facet-display
  "Sidebar with the facet filters."
  []
  (let [facet-names @(subscribe [:search/facet-names])]
    (when (seq facet-names)
      (into [:aside.facets {:aria-label "Filter results"}]
            (for [facet facet-names]
              ^{:key facet}
              [facet-filters facet])))))
